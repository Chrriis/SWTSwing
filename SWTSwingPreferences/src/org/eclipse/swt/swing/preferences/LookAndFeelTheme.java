package org.eclipse.swt.swing.preferences;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Dictionary;
import java.util.Hashtable;
import java.util.Map;

import javax.swing.UIManager;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.ui.css.swt.theme.ITheme;
import org.eclipse.e4.ui.css.swt.theme.IThemeEngine;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.resource.StringConverter;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.Bundle;
import org.osgi.framework.FrameworkUtil;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventConstants;
import org.osgi.service.event.EventHandler;

/**
 * Makes Eclipse theming follow the Swing look and feel.
 * <p>
 * The Eclipse light and dark themes set fixed colors on most widgets, which hides the look and feel. When one of them
 * becomes active, it is replaced by a generated theme that leaves widgets alone, but keeps the editor and syntax colors
 * that plug-ins contribute to the Eclipse theme of the same brightness.
 * </p>
 * <p>
 * This class is run as a model processor, because that happens before the workbench creates its theme engine.
 * </p>
 */
public final class LookAndFeelTheme implements EventHandler {

	static final String USE_LOOK_AND_FEEL_THEME = "useLookAndFeelTheme";

	private static final String PREFERENCES_NODE = "org.eclipse.swt.swing.preferences";
	private static final String E4_DARK = "org.eclipse.e4.ui.css.theme.e4_dark";
	private static final String E4_DEFAULT = "org.eclipse.e4.ui.css.theme.e4_default";
	/** Eclipse and its plug-ins treat a theme as dark if its id contains "dark". */
	private static final String THEME_ID_PREFIX = "org.eclipse.swt.swing.theme.";
	private static final String WORKBENCH_ID = "org-eclipse-ui-workbench";

	@Execute
	public void install() {
		if (!EditorColorStartup.isSWTSwing()) {
			return;
		}
		Dictionary<String, Object> properties = new Hashtable<>();
		properties.put(EventConstants.EVENT_TOPIC, IThemeEngine.Events.THEME_CHANGED);
		FrameworkUtil.getBundle(LookAndFeelTheme.class).getBundleContext().registerService(EventHandler.class, this,
				properties);
	}

	/** The theme engine sends this event synchronously from the display thread. */
	@Override
	public void handleEvent(Event event) {
		if (event.getProperty(IThemeEngine.Events.THEME) instanceof ITheme theme
				&& event.getProperty(IThemeEngine.Events.THEME_ENGINE) instanceof IThemeEngine engine
				&& event.getProperty(IThemeEngine.Events.DEVICE) instanceof Display display
				&& (E4_DARK.equals(theme.getId()) || E4_DEFAULT.equals(theme.getId())) && isEnabled()) {
			activate(engine, display);
		}
	}

	/** Updates the generated theme after the look and feel of the running workbench was changed. */
	static void lookAndFeelChanged() {
		IThemeEngine engine = PlatformUI.getWorkbench().getService(IThemeEngine.class);
		if (engine != null && engine.getActiveTheme() != null
				&& engine.getActiveTheme().getId().startsWith(THEME_ID_PREFIX)) {
			activate(engine, Display.getCurrent());
		}
	}

	/**
	 * Without theming nothing adapts the editor colors, whose built-in defaults are made for a light background. Uses
	 * the values of the dark Eclipse theme as preference defaults for this session; user settings take precedence.
	 */
	static void applyDarkDefaultsWithoutTheming() {
		if (!isEnabled() || !Display.isSystemDarkTheme()
				|| PlatformUI.getWorkbench().getService(IThemeEngine.class) != null) {
			return;
		}
		Map<String, Map<String, String>> preferences = ThemeStyleSheets.read(E4_DARK).preferences();
		LookAndFeelColors.current(Display.getCurrent()).applyToDarkPreferences(preferences);
		preferences.forEach((id, values) -> {
			String bundleName = id.replace('-', '.');
			if (WORKBENCH_ID.equals(id)) {
				applyWorkbenchColors(bundleName, values);
			} else if (Platform.getBundle(bundleName) != null) {
				applyDefaults(bundleName, values);
			}
		});
	}

	private static void applyWorkbenchColors(String bundleName, Map<String, String> values) {
		IEclipsePreferences userValues = InstanceScope.INSTANCE.getNode(bundleName);
		ColorRegistry registry = PlatformUI.getWorkbench().getThemeManager().getCurrentTheme().getColorRegistry();
		values.forEach((key, value) -> {
			RGB color = StringConverter.asRGB(value, null);
			if (color != null && registry.hasValueFor(key) && userValues.get(key, null) == null) {
				registry.put(key, color);
			}
		});
	}

	private static void applyDefaults(String bundleName, Map<String, String> values) {
		IEclipsePreferences defaults = DefaultScope.INSTANCE.getNode(bundleName);
		IPreferenceStore store = EditorColorOverlay.getStore(bundleName);
		values.forEach((key, value) -> {
			String oldValue = store == null ? null : store.getString(key);
			defaults.put(key, value);
			// Changed defaults are not announced; editors that are already open need the event.
			if (store != null && !oldValue.equals(store.getString(key))) {
				store.firePropertyChangeEvent(key, oldValue, store.getString(key));
			}
		});
	}

	private static void activate(IThemeEngine engine, Display display) {
		boolean dark = Display.isSystemDarkTheme();
		String id = THEME_ID_PREFIX + (dark ? "dark." : "light.")
				+ UIManager.getLookAndFeel().getClass().getSimpleName();
		try {
			ITheme theme = engine.getThemes().stream().filter(candidate -> id.equals(candidate.getId())).findFirst()
					.orElse(null);
			if (theme == null) {
				Path styleSheet = Platform.getStateLocation(FrameworkUtil.getBundle(LookAndFeelTheme.class)).toPath()
						.resolve(id + ".css");
				Files.writeString(styleSheet, createStyleSheet(dark, LookAndFeelColors.current(display)));
				theme = engine.registerTheme(id, "SWTSwing (" + UIManager.getLookAndFeel().getName() + ")",
						styleSheet.toUri().toString());
			}
			// Not stored: the theme selected by the user stays in the preferences.
			engine.setTheme(theme, false);
		} catch (IOException | RuntimeException e) {
			log(IStatus.ERROR, "Could not adapt the Eclipse theme to the look and feel.", e);
		}
	}

	private static String createStyleSheet(boolean dark, LookAndFeelColors colors) {
		ThemeStyleSheets source = ThemeStyleSheets.read(dark ? E4_DARK : E4_DEFAULT);
		if (dark) {
			colors.applyToDarkPreferences(source.preferences());
		}
		StringBuilder css = new StringBuilder();
		source.preferences().forEach((id, values) -> {
			css.append("IEclipsePreferences#").append(id).append(" {\n\tpreferences:");
			values.forEach((key, value) -> css.append("\n\t\t'").append(key).append('=').append(value).append('\''));
			css.append(";\n}\n");
		});
		return css.append(source.definitions()).append(colors.definitionOverrides(source.definitions()))
				.append(colors.tabRules()).toString();
	}

	private static boolean isEnabled() {
		return ConfigurationScope.INSTANCE.getNode(PREFERENCES_NODE).getBoolean(USE_LOOK_AND_FEEL_THEME, true);
	}

	static void log(int severity, String message, Throwable error) {
		Bundle bundle = FrameworkUtil.getBundle(LookAndFeelTheme.class);
		Platform.getLog(bundle).log(new Status(severity, bundle.getSymbolicName(), message, error));
	}
}
