package org.eclipse.swt.swing.preferences;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.UIManager;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Display;

/** Colors of the active Swing look and feel, and their use in Eclipse preferences and theme definitions. */
record LookAndFeelColors(RGB background, RGB foreground, RGB textBackground, RGB textForeground, RGB selectionBackground,
		RGB selectionForeground, RGB infoBackground, RGB infoForeground, RGB link, RGB accent) {

	private static final Pattern COLOR_DEFINITION = Pattern.compile("ColorDefinition#(org-eclipse-ui-workbench-([A-Z_]+))");

	static LookAndFeelColors current(Display display) {
		RGB selection = system(display, SWT.COLOR_LIST_SELECTION);
		RGB link = system(display, SWT.COLOR_LINK_FOREGROUND);
		RGB accent = lookAndFeelColor("TabbedPane.underlineColor", lookAndFeelColor("Component.accentColor", selection));
		return new LookAndFeelColors(system(display, SWT.COLOR_WIDGET_BACKGROUND),
				system(display, SWT.COLOR_WIDGET_FOREGROUND), system(display, SWT.COLOR_LIST_BACKGROUND),
				system(display, SWT.COLOR_LIST_FOREGROUND), selection, system(display, SWT.COLOR_LIST_SELECTION_TEXT),
				system(display, SWT.COLOR_INFO_BACKGROUND), system(display, SWT.COLOR_INFO_FOREGROUND), link, accent);
	}

	/**
	 * Replaces the surface colors of the dark Eclipse theme. Syntax colors stay as they are, and only preferences
	 * that the theme sets are touched.
	 */
	void applyToDarkPreferences(Map<String, Map<String, String>> preferences) {
		Map<String, String> editors = preferences.getOrDefault("org-eclipse-ui-editors", Map.of());
		replace(editors, "AbstractTextEditor.Color.Background", textBackground);
		replace(editors, "AbstractTextEditor.Color.Foreground", textForeground);
		replace(editors, "AbstractTextEditor.Color.SelectionBackground", selectionBackground);
		replace(editors, "AbstractTextEditor.Color.SelectionForeground", selectionForeground);
		replace(editors, "currentLineColor", blend(textBackground, textForeground, 0.08));
		replace(editors, "lineNumberColor", blend(textBackground, textForeground, 0.5));
		replace(editors, "printMarginColor", blend(textBackground, textForeground, 0.2));
		replace(editors, "hyperlinkColor", link);

		Map<String, String> workbench = preferences.getOrDefault("org-eclipse-ui-workbench", Map.of());
		replace(workbench, "CONTENT_ASSIST_BACKGROUND_COLOR", textBackground);
		replace(workbench, "CONTENT_ASSIST_FOREGROUND_COLOR", textForeground);
		for (String prefix : new String[] { "org.eclipse.ui.workbench.INFORMATION_", "org.eclipse.ui.workbench.HOVER_" }) {
			replace(workbench, prefix + "BACKGROUND", infoBackground);
			replace(workbench, prefix + "FOREGROUND", infoForeground);
		}
		replace(workbench, "org.eclipse.jdt.ui.Javadoc.backgroundColor", infoBackground);
		replace(workbench, "org.eclipse.jdt.ui.Javadoc.foregroundColor", infoForeground);
		replace(workbench, "HYPERLINK_COLOR", link);
		replace(workbench, "ACTIVE_HYPERLINK_COLOR", link);
		replace(preferences.getOrDefault("org-eclipse-jdt-ui", Map.of()), "sourceHoverBackgroundColor", infoBackground);
	}

	/** Returns rules that give the color definitions found in the theme the colors of the look and feel. */
	String definitionOverrides(String definitions) {
		StringBuilder css = new StringBuilder();
		Matcher matcher = COLOR_DEFINITION.matcher(definitions);
		while (matcher.find()) {
			RGB color = definitionColor(matcher.group(2));
			if (color != null) {
				css.append("ColorDefinition#").append(matcher.group(1)).append(" { color: ").append(hex(color)).append("; }\n");
			}
		}
		return css.toString();
	}

	/** The tab folders are painted by an Eclipse renderer, not by Swing, and need explicit colors. */
	String tabRules() {
		return """
				CTabFolder {
					swt-tab-renderer: url('bundleclass://org.eclipse.e4.ui.workbench.renderers.swt/org.eclipse.e4.ui.workbench.renderers.swt.CTabRendering');
					color: %2$s;
					swt-selected-tab-fill: %1$s;
					swt-unselected-tabs-color: %1$s %1$s 100%% 100%%;
					swt-outer-keyline-color: %3$s;
					swt-inner-keyline-color: %3$s;
					swt-tab-outline: %3$s;
					swt-draw-custom-tab-content-background: true;
					swt-unselected-hot-tab-color-background: %4$s;
					swt-selected-tab-highlight: %5$s;
					swt-selected-highlight-top: false;
				}
				CTabFolder.active, .MPartStack.active { swt-selected-tab-highlight: %6$s; }
				CTabItem { color: %5$s; }
				CTabItem:selected { color: %2$s; }
				CTabItem.busy { color: %5$s; }
				#org-eclipse-ui-editorss { swt-tab-height: 8px; }
				#org-eclipse-ui-editorss CTabFolder { swt-selected-tab-fill: %7$s; swt-selected-highlight-top: true; }
				.MPart.busy { font-style: italic; }
				.MPart.highlighted { font-weight: bold; }
				.DragFeedback { background-color: %3$s; }
				.ModifiedDragFeedback { background-color: %6$s; }
				""".formatted(hex(background), hex(foreground), hex(border()), hex(blend(background, foreground, 0.1)),
				hex(mutedForeground()), hex(accent), hex(textBackground));
	}

	private RGB definitionColor(String name) {
		if (name.equals("LINK_COLOR")) {
			return link;
		}
		if (name.contains("KEYLINE") || name.contains("OUTLINE")) {
			return border();
		}
		if (name.endsWith("UNSELECTED_TEXT_COLOR")) {
			return mutedForeground();
		}
		if (name.endsWith("TAB_TEXT_COLOR") || name.endsWith("SELECTED_TEXT_COLOR") || name.equals("DARK_FOREGROUND")) {
			return foreground;
		}
		if (name.contains("TABS_COLOR") || name.contains("TAB_BG") || name.equals("DARK_BACKGROUND")
				|| name.equals("SECONDARY_BACKGROUND")) {
			return background;
		}
		return null;
	}

	private RGB border() {
		return blend(background, foreground, 0.2);
	}

	private RGB mutedForeground() {
		return blend(background, foreground, 0.65);
	}

	private static void replace(Map<String, String> preferences, String key, RGB color) {
		if (preferences.containsKey(key)) {
			preferences.put(key, color.red + "," + color.green + "," + color.blue);
		}
	}

	private static RGB blend(RGB from, RGB to, double amount) {
		return new RGB(blend(from.red, to.red, amount), blend(from.green, to.green, amount),
				blend(from.blue, to.blue, amount));
	}

	private static int blend(int from, int to, double amount) {
		return (int) Math.round(from + (to - from) * amount);
	}

	private static String hex(RGB color) {
		return String.format("#%02x%02x%02x", color.red, color.green, color.blue);
	}

	private static RGB system(Display display, int id) {
		return display.getSystemColor(id).getRGB();
	}

	private static RGB lookAndFeelColor(String key, RGB fallback) {
		java.awt.Color color = UIManager.getColor(key);
		return color == null ? fallback : new RGB(color.getRed(), color.getGreen(), color.getBlue());
	}
}
