package org.eclipse.swt.swing.preferences;

import java.util.Arrays;

import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferenceConverter;
import org.eclipse.jface.resource.FontRegistry;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.swt.SWTException;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IStartup;
import org.eclipse.ui.editors.text.EditorsUI;
import org.eclipse.ui.PlatformUI;

/** Applies a monospaced default to the inherited Eclipse editor text font. */
public final class SWTSwingFontStartup implements IStartup {

	@Override
	public void earlyStartup() {
		if (!isSWTSwingActive()) {
			return;
		}
		Display display = PlatformUI.getWorkbench().getDisplay();
		if (display.isDisposed()) {
			return;
		}
		try {
			if (Thread.currentThread() == display.getThread()) {
				useMonospacedInheritedTextFont(display);
			} else {
				display.syncExec(() -> useMonospacedInheritedTextFont(display));
			}
		} catch (SWTException e) {
			if (!display.isDisposed()) {
				throw e;
			}
		}
	}

	private static void useMonospacedInheritedTextFont(Display display) {
		FontData[] systemFont = display.getSystemFont().getFontData();
		if (systemFont.length == 0) {
			return;
		}
		IPreferenceStore editorPreferences;
		try {
			editorPreferences = EditorsUI.getPreferenceStore();
		} catch (LinkageError | RuntimeException e) {
			return;
		}
		if (!editorPreferences.isDefault(JFaceResources.TEXT_FONT)) {
			return;
		}
		FontData[] monospaced = Arrays.stream(systemFont)
				.map(data -> new FontData("Monospaced", data.getHeight(), data.getStyle()))
				.toArray(FontData[]::new);
		PreferenceConverter.setDefault(editorPreferences, JFaceResources.TEXT_FONT, monospaced[0]);
		FontRegistry registry = JFaceResources.getFontRegistry();
		registry.put(JFaceResources.TEXT_FONT, monospaced);
	}

	private static boolean isSWTSwingActive() {
		try {
			Class.forName("org.eclipse.swt.swtswing.SWT_Swing", false,
					SWTSwingFontStartup.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}
}
