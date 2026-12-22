package org.eclipse.swt.swing.preferences;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.runtime.IConfigurationElement;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;

/**
 * The parts of an Eclipse CSS theme that do not style widgets: the preference values (editor, syntax and hover
 * colors) and the color and font definitions that the installed plug-ins contribute to it. Rules for widgets are
 * dropped, because their fixed colors would replace those of the Swing look and feel.
 */
final class ThemeStyleSheets {

	private static final String EXTENSION_POINT = "org.eclipse.e4.ui.css.swt.theme";
	private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
	private static final Pattern IMPORT = Pattern.compile("@import\\s+(?:url\\(\\s*)?[\"']?([^\"')\\s;]+)[\"']?\\s*\\)?\\s*;");
	private static final Pattern RULE = Pattern.compile("([^{}]+)\\{([^{}]*)\\}");
	private static final Pattern PREFERENCES_SELECTOR = Pattern.compile("IEclipsePreferences#([\\w-]+)(?::[\\w-]+)?");
	private static final Pattern DEFINITION_SELECTOR = Pattern.compile("(?:ThemesExtension|ColorDefinition|FontDefinition)\\b.*",
			Pattern.DOTALL);
	private static final Pattern PREFERENCE = Pattern.compile("'([^'=]+)=([^']*)'|\"([^\"=]+)=([^\"]*)\"");

	private final Map<String, Map<String, String>> preferences = new LinkedHashMap<>();
	private final StringBuilder definitions = new StringBuilder();
	private final Set<String> visited = new HashSet<>();

	private ThemeStyleSheets() {
	}

	/** Reads the base style sheet of the theme and all style sheets that plug-ins add to it. */
	static ThemeStyleSheets read(String themeId) {
		ThemeStyleSheets result = new ThemeStyleSheets();
		IConfigurationElement[] elements = Platform.getExtensionRegistry().getConfigurationElementsFor(EXTENSION_POINT);
		for (IConfigurationElement element : elements) {
			String os = element.getAttribute("os");
			if ("theme".equals(element.getName()) && themeId.equals(element.getAttribute("id"))
					&& (os == null || os.contains(Platform.getOS()))) {
				result.readContribution(element, element.getAttribute("basestylesheeturi"));
			}
		}
		for (IConfigurationElement element : elements) {
			if (!"stylesheet".equals(element.getName())) {
				continue;
			}
			for (IConfigurationElement theme : element.getChildren("themeid")) {
				if (themeId.equals(theme.getAttribute("refid"))) {
					result.readContribution(element, element.getAttribute("uri"));
				}
			}
		}
		return result;
	}

	/** Preference values by CSS id (the bundle name with dashes instead of dots) and preference key. */
	Map<String, Map<String, String>> preferences() {
		return preferences;
	}

	/** The rules for color and font definitions, unchanged. */
	String definitions() {
		return definitions.toString();
	}

	private void readContribution(IConfigurationElement element, String uri) {
		if (uri == null) {
			return;
		}
		String location = uri.startsWith("platform:/") ? uri
				: "platform:/plugin/" + element.getContributor().getName() + "/" + uri;
		readStyleSheet(location.replace("$os$", Platform.getOS()).replace("$ws$", Platform.getWS()));
	}

	private void readStyleSheet(String location) {
		if (!visited.add(location)) {
			return;
		}
		String css;
		try (InputStream input = URI.create(location).toURL().openStream()) {
			css = new String(input.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException | IllegalArgumentException e) {
			LookAndFeelTheme.log(IStatus.WARNING, "Could not read the style sheet " + location, e);
			return;
		}
		css = COMMENT.matcher(css).replaceAll("");
		Matcher imports = IMPORT.matcher(css);
		while (imports.find()) {
			String target = imports.group(1);
			readStyleSheet(target.startsWith("platform:/") ? target
					: location.substring(0, location.lastIndexOf('/') + 1) + target);
		}
		Matcher rules = RULE.matcher(imports.replaceAll(""));
		while (rules.find()) {
			readRule(rules.group(1).trim(), rules.group(2));
		}
	}

	private void readRule(String selectors, String body) {
		if (DEFINITION_SELECTOR.matcher(selectors).matches()) {
			definitions.append(selectors).append(" {").append(body).append("}\n");
			return;
		}
		for (String selector : selectors.split(",")) {
			Matcher node = PREFERENCES_SELECTOR.matcher(selector.trim());
			if (!node.matches()) {
				continue;
			}
			Map<String, String> values = preferences.computeIfAbsent(node.group(1), ignored -> new LinkedHashMap<>());
			Matcher preference = PREFERENCE.matcher(body);
			while (preference.find()) {
				boolean singleQuoted = preference.group(1) != null;
				values.put(preference.group(singleQuoted ? 1 : 3).trim(), preference.group(singleQuoted ? 2 : 4).trim());
			}
		}
	}
}
