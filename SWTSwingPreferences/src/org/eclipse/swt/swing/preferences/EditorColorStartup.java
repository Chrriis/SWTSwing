package org.eclipse.swt.swing.preferences;

import java.util.Optional;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.jface.preference.PreferenceDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IStartup;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchListener;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.Bundle;

/** Installs a temporary editor-color overlay for a selected, supported SWTSwing look and feel. */
public final class EditorColorStartup implements IStartup, IWorkbenchListener {

	private static final String PREFERENCES_NODE = "org.eclipse.swt.swing.preferences";
	private static final String LOOK_AND_FEEL = "lookAndFeel";
	private static final String USE_EDITOR_SCHEME = "useEditorScheme";
	private static final String LOOK_AND_FEEL_PROPERTY = "swt.swing.laf";
	private static final String EDITORS_BUNDLE = "org.eclipse.ui.editors";
	private static final String JDT_UI_BUNDLE = "org.eclipse.jdt.ui";
	private static final String PREFERENCE_DIALOG_DATA = EditorColorStartup.class.getName() + ".preferenceDialog";

	private static volatile EditorColorStartup activeInstance;
	private final Listener preferenceDialogShowListener = this::handleWidgetShow;

	private volatile EditorColorOverlay overlay;
	private volatile EditorScheme scheme;
	private volatile Display display;
	private volatile boolean shuttingDown;
	private int openPreferenceDialogs;
	private boolean overlayPaused;

	@Override
	public void earlyStartup() {
		if (!isSWTSwing()) {
			return;
		}
		try {
			runOnDisplay(PlatformUI.getWorkbench().getDisplay(), LookAndFeelTheme::applyDarkDefaultsWithoutTheming);
		} catch (RuntimeException | LinkageError e) {
			log(IStatus.ERROR, "Could not apply dark editor colors.", e);
		}
		if (Platform.getBundle(EDITORS_BUNDLE) == null
				|| Platform.getBundle(JDT_UI_BUNDLE) == null) {
			return;
		}
		IEclipsePreferences preferences = ConfigurationScope.INSTANCE.getNode(PREFERENCES_NODE);
		if (!preferences.getBoolean(USE_EDITOR_SCHEME, true)) {
			return;
		}
		String lookAndFeel = preferences.get(LOOK_AND_FEEL, System.getProperty(LOOK_AND_FEEL_PROPERTY));
		if (lookAndFeel == null || lookAndFeel.isBlank()) {
			return;
		}
		Optional<EditorScheme> selectedScheme = EditorSchemeRegistry.load(lookAndFeel.trim());
		if (selectedScheme.isEmpty()) {
			return;
		}

		IWorkbench workbench = PlatformUI.getWorkbench();
		Display workbenchDisplay = workbench.getDisplay();
		display = workbenchDisplay;
		scheme = selectedScheme.get();
		workbench.addWorkbenchListener(this);
		try {
			runOnDisplay(workbenchDisplay, () -> {
				if (workbenchDisplay.isDisposed()) {
					return;
				}
				activeInstance = this;
				workbenchDisplay.addFilter(SWT.Show, preferenceDialogShowListener);
				installOverlay();
			});
		} catch (RuntimeException | LinkageError e) {
			log(IStatus.ERROR, "Could not initialize the SWTSwing editor scheme.", e);
		}
	}

	@Override
	public boolean preShutdown(IWorkbench workbench, boolean forced) {
		shuttingDown = true;
		Display currentDisplay = display;
		if (currentDisplay != null && !currentDisplay.isDisposed()) {
			try {
				runOnDisplay(currentDisplay, () -> {
					currentDisplay.removeFilter(SWT.Show, preferenceDialogShowListener);
					openPreferenceDialogs = 0;
					restoreOverlay();
				});
			} catch (RuntimeException | LinkageError e) {
				log(IStatus.ERROR, "Could not restore the Eclipse editor colors before shutdown.", e);
			}
		}
		return true;
	}

	@Override
	public void postShutdown(IWorkbench workbench) {
		if (activeInstance == this) {
			activeInstance = null;
		}
	}

	private void handleWidgetShow(Event event) {
		if (shuttingDown || !(event.widget instanceof Shell shell)
				|| !(shell.getData() instanceof PreferenceDialog)) {
			return;
		}
		if (shell.getData(PREFERENCE_DIALOG_DATA) == this) {
			return;
		}
		shell.setData(PREFERENCE_DIALOG_DATA, this);
		openPreferenceDialogs++;
		if (openPreferenceDialogs == 1) {
			overlayPaused = true;
			restoreOverlay();
		}
		shell.addDisposeListener(disposeEvent -> {
			if (shell.getData(PREFERENCE_DIALOG_DATA) != this) {
				return;
			}
			shell.setData(PREFERENCE_DIALOG_DATA, null);
			openPreferenceDialogs = Math.max(0, openPreferenceDialogs - 1);
			if (openPreferenceDialogs == 0) {
				scheduleOverlayResume();
			}
		});
	}

	private void scheduleOverlayResume() {
		Display currentDisplay = display;
		if (!overlayPaused || shuttingDown || currentDisplay == null || currentDisplay.isDisposed()) {
			return;
		}
		currentDisplay.asyncExec(() -> {
			if (currentDisplay.isDisposed() || shuttingDown || openPreferenceDialogs > 0 || !overlayPaused) {
				return;
			}
			installOverlay();
			overlayPaused = false;
		});
	}

	private void installOverlay() {
		if (overlay != null || scheme == null || shuttingDown) {
			return;
		}
		try {
			EditorColorOverlay candidate = new EditorColorOverlay();
			candidate.apply(scheme);
			overlay = candidate;
		} catch (RuntimeException | LinkageError e) {
			log(IStatus.ERROR, "Could not apply the selected SWTSwing editor scheme.", e);
		}
	}

	private void restoreOverlay() {
		EditorColorOverlay active = overlay;
		overlay = null;
		if (active == null) {
			return;
		}
		try {
			active.restore();
		} catch (RuntimeException | LinkageError e) {
			log(IStatus.ERROR, "Could not restore the Eclipse editor colors.", e);
		}
	}

	private static void runOnDisplay(Display display, Runnable runnable) {
		if (display.isDisposed()) {
			return;
		}
		if (Thread.currentThread() == display.getThread()) {
			runnable.run();
		} else {
			display.syncExec(runnable);
		}
	}

	static boolean isSWTSwing() {
		try {
			Class.forName("org.eclipse.swt.swtswing.SWT_Swing", false, Display.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}

	private static void log(int severity, String message, Throwable error) {
		Bundle bundle = Platform.getBundle("org.eclipse.swt.swing.preferences");
		if (bundle != null) {
			Platform.getLog(bundle).log(new Status(severity, bundle.getSymbolicName(), message, error));
		}
	}
}
