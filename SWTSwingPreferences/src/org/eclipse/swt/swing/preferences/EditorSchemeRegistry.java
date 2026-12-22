package org.eclipse.swt.swing.preferences;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Maps supported Swing look and feels to bundled IntelliJ editor schemes. */
public final class EditorSchemeRegistry {

	private record SchemeResource(String name, String path) {
	}

	private static final Map<String, SchemeResource> LOOK_AND_FEEL_SCHEMES = Map.of(
			"com.formdev.flatlaf.FlatIntelliJLaf", new SchemeResource("IntelliJ Light", "IntelliJLight.xml"),
			"com.formdev.flatlaf.FlatDarculaLaf", new SchemeResource("Darcula", "Darcula.xml"),
			"com.formdev.flatlaf.intellijthemes.FlatDraculaIJTheme", new SchemeResource("Dracula", "Dracula.xml"),
			"com.formdev.flatlaf.intellijthemes.FlatHighContrastIJTheme", new SchemeResource("High contrast", "HighContrast.xml"));

	private static final Map<String, String> SCHEME_RESOURCES = Map.of(
			"IntelliJ Light", "IntelliJLight.xml",
			"Darcula", "Darcula.xml",
			"Dracula", "Dracula.xml",
			"High contrast", "HighContrast.xml");

	private EditorSchemeRegistry() {
	}

	/** Returns whether a complete, parseable scheme is bundled for this look-and-feel class. */
	public static boolean hasScheme(String lafClassName) {
		return load(lafClassName).isPresent();
	}

	/** Loads a scheme and any bundled parent schemes. Missing optional parents use Eclipse defaults. */
	public static Optional<EditorScheme> load(String lafClassName) {
		// Map.of rejects null keys; no selected look and feel means no scheme.
		SchemeResource resource = lafClassName == null ? null : LOOK_AND_FEEL_SCHEMES.get(lafClassName);
		if (resource == null) {
			return Optional.empty();
		}
		return loadScheme(resource.name(), new HashSet<>());
	}

	private static Optional<EditorScheme> loadScheme(String schemeName, Set<String> ancestors) {
		String path = SCHEME_RESOURCES.get(schemeName);
		if (path == null || !ancestors.add(schemeName)) {
			return Optional.empty();
		}
		try (InputStream input = EditorSchemeRegistry.class.getResourceAsStream("schemes/" + path)) {
			if (input == null) {
				return Optional.empty();
			}
			return Optional.of(EditorScheme.parse(input, parent -> loadScheme(parent, ancestors)));
		} catch (Exception | LinkageError e) {
			return Optional.empty();
		}
	}
}
