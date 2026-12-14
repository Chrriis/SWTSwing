package org.eclipse.swt.swing.preferences;

import java.io.InputStream;
import java.io.StringReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.swt.graphics.RGB;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** Parsed IntelliJ color scheme. Unsupported IntelliJ attributes are retained but never interpreted. */
public final class EditorScheme {

	/** The foreground and background colors of one named IntelliJ text attribute. */
	public record Attribute(RGB foreground, RGB background) {
	}

	private record RawAttribute(String baseName, RGB foreground, RGB background) {
	}

	private final String name;
	private final String parentName;
	private final Map<String, RGB> colors;
	private final Map<String, Attribute> attributes;

	private EditorScheme(String name, String parentName, Map<String, RGB> colors,
			Map<String, Attribute> attributes) {
		this.name = name;
		this.parentName = parentName;
		this.colors = Collections.unmodifiableMap(new HashMap<>(colors));
		this.attributes = Collections.unmodifiableMap(new HashMap<>(attributes));
	}

	static EditorScheme parse(InputStream input, Function<String, Optional<EditorScheme>> parentResolver)
			throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
		factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		factory.setXIncludeAware(false);
		factory.setExpandEntityReferences(false);
		setAttributeIfSupported(factory, XMLConstants.ACCESS_EXTERNAL_DTD, "");
		setAttributeIfSupported(factory, XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
		var builder = factory.newDocumentBuilder();
		builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
		builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
			@Override
			public void fatalError(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException {
				throw e;
			}
		});
		Document document = builder.parse(input);
		Element root = document.getDocumentElement();
		if (root == null || !"scheme".equals(root.getTagName())) {
			throw new IllegalArgumentException("Not an IntelliJ color scheme document");
		}

		String parentName = emptyToNull(root.getAttribute("parent_scheme"));
		EditorScheme parent = parentName == null ? null : parentResolver.apply(parentName).orElse(null);
		Map<String, RGB> colors = parent == null ? new HashMap<>() : new HashMap<>(parent.colors);
		readColors(root, colors);

		Map<String, RawAttribute> local = readAttributes(root);
		Map<String, Attribute> inherited = parent == null ? Map.of() : parent.attributes;
		Map<String, Attribute> attributes = new HashMap<>(inherited);
		Map<String, Attribute> resolved = new HashMap<>();
		for (String attributeName : local.keySet()) {
			Attribute attribute = resolveAttribute(attributeName, local, inherited, resolved, new HashSet<>());
			if (attribute != null) {
				attributes.put(attributeName, attribute);
			}
		}
		return new EditorScheme(root.getAttribute("name"), parentName, colors, attributes);
	}

	public String getName() {
		return name;
	}

	public String getParentName() {
		return parentName;
	}

	/** Returns the explicit editor text background, if the scheme defines one. */
	public RGB getBackground() {
		Attribute text = attributes.get("TEXT");
		return text != null && text.background() != null ? text.background()
				: firstColor("EDITOR_BACKGROUND", "BACKGROUND");
	}

	/** Returns the editor text foreground, falling back to the default identifier color. */
	public RGB getForeground() {
		RGB text = attributeForeground("TEXT");
		return text != null ? text : attributeForeground("DEFAULT_IDENTIFIER", "DEFAULT_ATTRIBUTE");
	}

	public RGB getCaretColor() {
		return colors.get("CARET_COLOR");
	}

	public RGB getSelectionBackground() {
		return colors.get("SELECTION_BACKGROUND");
	}

	public RGB getSelectionForeground() {
		return colors.get("SELECTION_FOREGROUND");
	}

	public RGB getAttributeForeground(String... names) {
		return attributeForeground(names);
	}

	public Map<String, Attribute> getAttributes() {
		return attributes;
	}

	private RGB attributeForeground(String... names) {
		for (String attributeName : names) {
			Attribute attribute = attributes.get(attributeName);
			if (attribute != null && attribute.foreground() != null) {
				return attribute.foreground();
			}
		}
		return null;
	}

	private RGB firstColor(String... names) {
		for (String colorName : names) {
			RGB color = colors.get(colorName);
			if (color != null) {
				return color;
			}
		}
		return null;
	}

	private static void readColors(Element root, Map<String, RGB> colors) {
		Element section = firstChild(root, "colors");
		if (section == null) {
			return;
		}
		for (Element option : children(section, "option")) {
			String name = option.getAttribute("name");
			RGB color = parseColor(option.getAttribute("value"));
			if (!name.isBlank() && color != null) {
				colors.put(name, color);
			}
		}
	}

	private static Map<String, RawAttribute> readAttributes(Element root) {
		Map<String, RawAttribute> attributes = new HashMap<>();
		Element section = firstChild(root, "attributes");
		if (section == null) {
			return attributes;
		}
		for (Element option : children(section, "option")) {
			String name = option.getAttribute("name");
			if (name.isBlank()) {
				continue;
			}
			Element value = firstChild(option, "value");
			Element values = value == null ? option : value;
			RGB foreground = null;
			RGB background = null;
			for (Element valueOption : children(values, "option")) {
				RGB color = parseColor(valueOption.getAttribute("value"));
				if ("FOREGROUND".equals(valueOption.getAttribute("name"))) {
					foreground = color;
				} else if ("BACKGROUND".equals(valueOption.getAttribute("name"))) {
					background = color;
				}
			}
			attributes.put(name, new RawAttribute(emptyToNull(option.getAttribute("baseAttributes")), foreground,
					background));
		}
		return attributes;
	}

	private static Attribute resolveAttribute(String name, Map<String, RawAttribute> local,
			Map<String, Attribute> inherited, Map<String, Attribute> resolved, Set<String> ancestors) {
		Attribute cached = resolved.get(name);
		if (cached != null) {
			return cached;
		}
		RawAttribute raw = local.get(name);
		if (raw == null) {
			return inherited.get(name);
		}
		if (!ancestors.add(name)) {
			return inherited.get(name);
		}
		Attribute base = raw.baseName() == null ? null
				: local.containsKey(raw.baseName())
						? resolveAttribute(raw.baseName(), local, inherited, resolved, ancestors)
						: inherited.get(raw.baseName());
			Attribute result = new Attribute(
					raw.foreground() != null ? raw.foreground() : base == null ? null : base.foreground(),
					raw.background() != null ? raw.background() : base == null ? null : base.background());
			ancestors.remove(name);
			resolved.put(name, result);
			return result;
	}

	private static RGB parseColor(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String hex = value.trim();
		if (hex.startsWith("#")) {
			hex = hex.substring(1);
		}
		if (hex.length() == 8) {
			hex = hex.substring(0, 6);
		}
		if (hex.isEmpty() || hex.length() > 6 || !hex.matches("[0-9a-fA-F]+")) {
			return null;
		}
		hex = "0".repeat(6 - hex.length()) + hex;
		try {
			return new RGB(Integer.parseInt(hex.substring(0, 2), 16), Integer.parseInt(hex.substring(2, 4), 16),
					Integer.parseInt(hex.substring(4, 6), 16));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static void setAttributeIfSupported(DocumentBuilderFactory factory, String name, String value) {
		try {
			factory.setAttribute(name, value);
		} catch (IllegalArgumentException e) {
			// The required DOCTYPE and external-entity features above still prevent external access.
		}
	}

	private static String emptyToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}

	private static Element firstChild(Element parent, String name) {
		for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
			if (node instanceof Element element && name.equals(element.getTagName())) {
				return element;
			}
		}
		return null;
	}

	private static java.util.List<Element> children(Element parent, String name) {
		java.util.List<Element> result = new java.util.ArrayList<>();
		NodeList nodes = parent.getChildNodes();
		for (int i = 0; i < nodes.getLength(); i++) {
			Node node = nodes.item(i);
			if (node instanceof Element element && name.equals(element.getTagName())) {
				result.add(element);
			}
		}
		return result;
	}
}
