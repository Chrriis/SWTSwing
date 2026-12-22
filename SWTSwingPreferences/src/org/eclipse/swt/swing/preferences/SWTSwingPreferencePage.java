package org.eclipse.swt.swing.preferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.swing.UIManager;
import javax.swing.UIManager.LookAndFeelInfo;

import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.swtswing.SWT_Swing;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.PlatformUI;
import org.osgi.service.prefs.BackingStoreException;

/**
 * General &gt; Appearance &gt; SWTSwing: selects the Swing look and feel.
 * <p>
 * The selected look and feel is stored in the configuration scope and can be applied to open windows
 * immediately. Scale and editor-scheme changes still require a workbench restart. A stored look and feel
 * overrides {@code -Dswt.swing.laf}.
 * </p>
 */
public class SWTSwingPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

	/** Must match the node and key read by SWTSwing. */
	private static final String PREFERENCES_NODE = "org.eclipse.swt.swing.preferences";
	private static final String LOOK_AND_FEEL = "lookAndFeel";
	private static final String JAVA2D_SCALE = "sun.java2d.uiScale";
	private static final String FLATLAF_SCALE = "flatlaf.uiScale";
	private static final String USE_EDITOR_SCHEME = "useEditorScheme";

	private static final String LOOK_AND_FEEL_PROPERTY = "swt.swing.laf";

	/** Look and feels shipped with SWTSwing (flatlaf.jar on the fragment's Bundle-ClassPath). */
	private static final String[][] FLATLAF_LOOK_AND_FEELS = {
			{ "FlatLaf Light", "com.formdev.flatlaf.FlatLightLaf" },
			{ "FlatLaf Dark", "com.formdev.flatlaf.FlatDarkLaf" },
			{ "FlatLaf IntelliJ", "com.formdev.flatlaf.FlatIntelliJLaf" },
			{ "FlatLaf Darcula", "com.formdev.flatlaf.FlatDarculaLaf" },
			{ "FlatLaf macOS Light", "com.formdev.flatlaf.themes.FlatMacLightLaf" },
			{ "FlatLaf macOS Dark", "com.formdev.flatlaf.themes.FlatMacDarkLaf" },
	};

	private static final String[][] INTELLIJ_LOOK_AND_FEELS = {
			{ "Arc" , "com.formdev.flatlaf.intellijthemes.FlatArcIJTheme"},
			{ "Arc - Orange" , "com.formdev.flatlaf.intellijthemes.FlatArcOrangeIJTheme"},
			{ "Arc Dark" , "com.formdev.flatlaf.intellijthemes.FlatArcDarkIJTheme"},
			{ "Arc Dark - Orange" , "com.formdev.flatlaf.intellijthemes.FlatArcDarkOrangeIJTheme"},
			{ "Carbon" , "com.formdev.flatlaf.intellijthemes.FlatCarbonIJTheme"},
			{ "Cobalt 2" , "com.formdev.flatlaf.intellijthemes.FlatCobalt2IJTheme"},
			{ "Cyan light" , "com.formdev.flatlaf.intellijthemes.FlatCyanLightIJTheme"},
			{ "Dark Flat" , "com.formdev.flatlaf.intellijthemes.FlatDarkFlatIJTheme"},
			{ "Dark purple" , "com.formdev.flatlaf.intellijthemes.FlatDarkPurpleIJTheme"},
			{ "Dracula" , "com.formdev.flatlaf.intellijthemes.FlatDraculaIJTheme"},
			{ "Gradianto Dark Fuchsia" , "com.formdev.flatlaf.intellijthemes.FlatGradiantoDarkFuchsiaIJTheme"},
			{ "Gradianto Deep Ocean" , "com.formdev.flatlaf.intellijthemes.FlatGradiantoDeepOceanIJTheme"},
			{ "Gradianto Midnight Blue" , "com.formdev.flatlaf.intellijthemes.FlatGradiantoMidnightBlueIJTheme"},
			{ "Gradianto Nature Green" , "com.formdev.flatlaf.intellijthemes.FlatGradiantoNatureGreenIJTheme"},
			{ "Gray" , "com.formdev.flatlaf.intellijthemes.FlatGrayIJTheme"},
			{ "Gruvbox Dark Hard" , "com.formdev.flatlaf.intellijthemes.FlatGruvboxDarkHardIJTheme"},
			{ "Hiberbee Dark" , "com.formdev.flatlaf.intellijthemes.FlatHiberbeeDarkIJTheme"},
			{ "High Contrast" , "com.formdev.flatlaf.intellijthemes.FlatHighContrastIJTheme"},
			{ "Light Flat" , "com.formdev.flatlaf.intellijthemes.FlatLightFlatIJTheme"},
			{ "Material Design Dark" , "com.formdev.flatlaf.intellijthemes.FlatMaterialDesignDarkIJTheme"},
			{ "Monocai" , "com.formdev.flatlaf.intellijthemes.FlatMonocaiIJTheme"},
			{ "Monokai Pro" , "com.formdev.flatlaf.intellijthemes.FlatMonokaiProIJTheme"},
			{ "Nord" , "com.formdev.flatlaf.intellijthemes.FlatNordIJTheme"},
			{ "One Dark" , "com.formdev.flatlaf.intellijthemes.FlatOneDarkIJTheme"},
			{ "Solarized Dark" , "com.formdev.flatlaf.intellijthemes.FlatSolarizedDarkIJTheme"},
			{ "Solarized Light" , "com.formdev.flatlaf.intellijthemes.FlatSolarizedLightIJTheme"},
			{ "Spacegray" , "com.formdev.flatlaf.intellijthemes.FlatSpacegrayIJTheme"},
			{ "Vuesion" , "com.formdev.flatlaf.intellijthemes.FlatVuesionIJTheme"},
			{ "Xcode-Dark" , "com.formdev.flatlaf.intellijthemes.FlatXcodeDarkIJTheme"},
			{ "Arc Dark (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTArcDarkIJTheme"},
			{ "Atom One Dark (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTAtomOneDarkIJTheme"},
			{ "Atom One Light (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTAtomOneLightIJTheme"},
			{ "Dracula (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTDraculaIJTheme"},
			{ "GitHub (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTGitHubIJTheme"},
			{ "GitHub Dark (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTGitHubDarkIJTheme"},
			{ "Light Owl (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTLightOwlIJTheme"},
			{ "Material Darker (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialDarkerIJTheme"},
			{ "Material Deep Ocean (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialDeepOceanIJTheme"},
			{ "Material Lighter (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialLighterIJTheme"},
			{ "Material Oceanic (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialOceanicIJTheme"},
			{ "Material Palenight (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialPalenightIJTheme"},
			{ "Monokai Pro (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMonokaiProIJTheme"},
			{ "Moonlight (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMoonlightIJTheme"},
			{ "Night Owl (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTNightOwlIJTheme"},
			{ "Solarized Dark (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTSolarizedDarkIJTheme"},
			{ "Solarized Light (Material)" , "com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTSolarizedLightIJTheme"},
	};

	/** Class names in combo order; null stands for the default. */
	private final List<String> classNames = new ArrayList<>();

	private Combo combo;
	private Text java2dScale;
	private Text flatlafScale;
	private Label scaleSummary;
	private Label activeLookAndFeel;
	private Button useEditorScheme;
	private Button useLookAndFeelTheme;
	private boolean pendingUseEditorScheme;
	private boolean resetEditorSchemePreference;

	@Override
	public void init(IWorkbench workbench) {
		setDescription("Swing look and feel used by SWTSwing. Look-and-feel changes apply immediately; scale and editor-scheme changes require a restart.");
	}

	@Override
	protected Control createContents(Composite parent) {
		Composite composite = new Composite(parent, SWT.NONE);
		composite.setLayout(new GridLayout(2, false));

		if (!isSWTSwing()) {
			Label label = new Label(composite, SWT.WRAP);
			label.setText("SWTSwing is not active in this installation.");
			noDefaultAndApplyButton();
			return composite;
		}

		new Label(composite, SWT.NONE).setText("&Look and feel:");
		combo = new Combo(composite, SWT.DROP_DOWN | SWT.READ_ONLY);
		combo.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		fillCombo();
		select(getStoredLookAndFeel());
		combo.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				updateEditorSchemeAvailability();
				updateScalePresentation();
			}
		});

		IEclipsePreferences preferences = ConfigurationScope.INSTANCE.getNode(PREFERENCES_NODE);
		pendingUseEditorScheme = preferences.getBoolean(USE_EDITOR_SCHEME, true);
		useEditorScheme = new Button(composite, SWT.CHECK);
		GridData editorSchemeData = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
		useEditorScheme.setLayoutData(editorSchemeData);
		useEditorScheme.setText("Use editor scheme from selected look and feel");
		useEditorScheme.setToolTipText("When no bundled scheme is available, Eclipse editor colors are used.");
		useEditorScheme.setSelection(pendingUseEditorScheme);
		useEditorScheme.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				pendingUseEditorScheme = useEditorScheme.getSelection();
				resetEditorSchemePreference = false;
			}
		});
		updateEditorSchemeAvailability();

		useLookAndFeelTheme = new Button(composite, SWT.CHECK);
		useLookAndFeelTheme.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		useLookAndFeelTheme.setText("Adapt Eclipse theme and editor colors to the look and feel");
		useLookAndFeelTheme.setToolTipText("The look and feel decides whether light or dark Eclipse colors are used, "
				+ "and replaces the widget colors of the Eclipse light and dark themes.");
		useLookAndFeelTheme.setSelection(preferences.getBoolean(LookAndFeelTheme.USE_LOOK_AND_FEEL_THEME, true));

		new Label(composite, SWT.NONE).setText("Java2D scale:");
		java2dScale = new Text(composite, SWT.BORDER);
		java2dScale.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		java2dScale.setMessage("Auto or a positive number");
		java2dScale.setToolTipText("Sets " + JAVA2D_SCALE + " for every display in this Eclipse process.");
		java2dScale.setText(getInitialScale(JAVA2D_SCALE));

		new Label(composite, SWT.NONE).setText("FlatLaf adjustment:");
		flatlafScale = new Text(composite, SWT.BORDER);
		flatlafScale.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		flatlafScale.setMessage("Auto or a positive number");
		flatlafScale.setToolTipText("Sets " + FLATLAF_SCALE + "; it applies only when a FlatLaf is selected.");
		flatlafScale.setText(getInitialScale(FLATLAF_SCALE));

		scaleSummary = new Label(composite, SWT.WRAP);
		GridData scaleSummaryData = new GridData(SWT.FILL, SWT.TOP, true, false, 2, 1);
		scaleSummaryData.verticalIndent = 4;
		scaleSummary.setLayoutData(scaleSummaryData);
		ModifyListener scaleChangeListener = event -> updateScalePresentation();
		java2dScale.addModifyListener(scaleChangeListener);
		flatlafScale.addModifyListener(scaleChangeListener);
		updateScalePresentation();

		activeLookAndFeel = new Label(composite, SWT.WRAP);
		GridData currentData = new GridData(SWT.FILL, SWT.TOP, true, false, 2, 1);
		currentData.verticalIndent = 10;
		activeLookAndFeel.setLayoutData(currentData);
		updateActiveLookAndFeel();
		return composite;
	}

	private void updateActiveLookAndFeel() {
		if (activeLookAndFeel == null || activeLookAndFeel.isDisposed()) {
			return;
		}
		activeLookAndFeel.setText("Active look and feel: " + UIManager.getLookAndFeel().getName()
				+ "\nLook-and-feel changes apply to open windows immediately. Scale and editor-scheme changes require a restart.");
	}

	private void fillCombo() {
		String defaultLookAndFeel = System.getProperty(LOOK_AND_FEEL_PROPERTY);
		add(null, "Default (" + (defaultLookAndFeel != null ? defaultLookAndFeel : "platform look and feel") + ")");
		for (LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
			add(info.getClassName(), info.getName());
		}
		for (String[] lookAndFeel : FLATLAF_LOOK_AND_FEELS) {
			if (isAvailable(lookAndFeel[1])) {
				add(lookAndFeel[1], lookAndFeel[0]);
			}
		}
		for (String[] lookAndFeel : INTELLIJ_LOOK_AND_FEELS) {
			if (isAvailable(lookAndFeel[1])) {
				add(lookAndFeel[1], lookAndFeel[0]);
			}
		}
	}

	private void add(String className, String label) {
		if (className != null && classNames.contains(className)) {
			return;
		}
		classNames.add(className);
		combo.add(label);
	}

	private void select(String className) {
		if (className != null && !classNames.contains(className)) {
			// Keep a stored value that is not offered, e.g. a look and feel added by hand.
			add(className, className);
		}
		combo.select(classNames.indexOf(className));
	}

	@Override
	protected void performDefaults() {
		if (combo != null) {
			pendingUseEditorScheme = true;
			resetEditorSchemePreference = true;
			useEditorScheme.setSelection(true);
			useLookAndFeelTheme.setSelection(true);
			combo.select(0);
			java2dScale.setText(getSystemScaleOrAuto(JAVA2D_SCALE));
			flatlafScale.setText(getSystemScaleOrAuto(FLATLAF_SCALE));
			updateEditorSchemeAvailability();
			updateScalePresentation();
		}
		super.performDefaults();
	}

	@Override
	public boolean performOk() {
		if (combo == null) {
			return true;
		}
		String java2dValue = normalizeScale(java2dScale.getText());
		if (java2dValue == null) {
			setErrorMessage("Java2D scale must be Auto or a positive finite number.");
			return false;
		}
		String flatlafValue = normalizeScale(flatlafScale.getText());
		if (flatlafValue == null) {
			setErrorMessage("FlatLaf adjustment must be Auto or a positive finite number.");
			return false;
		}

		String selected = classNames.get(combo.getSelectionIndex());
		IEclipsePreferences preferences = ConfigurationScope.INSTANCE.getNode(PREFERENCES_NODE);
		String previousLookAndFeel = getStoredLookAndFeel();
		boolean lookAndFeelChanged = !Objects.equals(selected, previousLookAndFeel);
		boolean oldUseEditorScheme = preferences.getBoolean(USE_EDITOR_SCHEME, true);
		boolean desiredUseEditorScheme = resetEditorSchemePreference || pendingUseEditorScheme;
		boolean schemeChanged = oldUseEditorScheme != desiredUseEditorScheme;
		boolean themeChanged = preferences.getBoolean(LookAndFeelTheme.USE_LOOK_AND_FEEL_THEME, true)
				!= useLookAndFeelTheme.getSelection();
		boolean java2dScaleChanged = !Objects.equals(java2dValue, preferences.get(JAVA2D_SCALE, null));
		boolean flatlafScaleChanged = !Objects.equals(flatlafValue, preferences.get(FLATLAF_SCALE, null));
		boolean lafChangesEditorScheme = lookAndFeelChanged
				&& (oldUseEditorScheme || desiredUseEditorScheme)
				&& (EditorSchemeRegistry.hasScheme(previousLookAndFeel) || EditorSchemeRegistry.hasScheme(selected));

		if (lookAndFeelChanged) {
			String lookAndFeelToApply = selected == null ? System.getProperty(LOOK_AND_FEEL_PROPERTY) : selected;
			try {
				SWT_Swing.applyLookAndFeel(lookAndFeelToApply);
			} catch (Exception | LinkageError e) {
				setErrorMessage("Could not apply the selected look and feel: " + e.getMessage());
				return false;
			}
			updateActiveLookAndFeel();
		}

		if (selected == null) {
			preferences.remove(LOOK_AND_FEEL);
		} else {
			preferences.put(LOOK_AND_FEEL, selected);
		}
		preferences.putBoolean(LookAndFeelTheme.USE_LOOK_AND_FEEL_THEME, useLookAndFeelTheme.getSelection());
		preferences.put(JAVA2D_SCALE, java2dValue);
		preferences.put(FLATLAF_SCALE, flatlafValue);
		if (resetEditorSchemePreference) {
			preferences.remove(USE_EDITOR_SCHEME);
		} else {
			preferences.putBoolean(USE_EDITOR_SCHEME, desiredUseEditorScheme);
		}
		try {
			preferences.flush();
		} catch (BackingStoreException e) {
			if (lookAndFeelChanged) {
				String previousLookAndFeelToRestore = previousLookAndFeel == null
						? System.getProperty(LOOK_AND_FEEL_PROPERTY) : previousLookAndFeel;
				try {
					SWT_Swing.applyLookAndFeel(previousLookAndFeelToRestore);
					updateActiveLookAndFeel();
				} catch (Exception | LinkageError restoreError) {
					e.addSuppressed(restoreError);
				}
			}
			setErrorMessage("The look and feel and scale values could not be saved: " + e.getMessage());
			return false;
		}
		setErrorMessage(null);
		if (lookAndFeelChanged) {
			LookAndFeelTheme.lookAndFeelChanged();
		}
		resetEditorSchemePreference = false;
		boolean restartRequired = java2dScaleChanged || flatlafScaleChanged || schemeChanged || lafChangesEditorScheme
				|| themeChanged;
		if (restartRequired && MessageDialog.openQuestion(getShell(), "SWTSwing",
				"The look and feel is applied now. Scale, editor-scheme and theme-adaptation changes take effect after an Eclipse restart. Restart now?")) {
			Display.getCurrent().asyncExec(() -> PlatformUI.getWorkbench().restart());
		}
		return true;
	}

	private void updateEditorSchemeAvailability() {
		if (useEditorScheme == null || combo == null) {
			return;
		}
		if (useEditorScheme.isEnabled()) {
			pendingUseEditorScheme = useEditorScheme.getSelection();
		}
		boolean available = EditorSchemeRegistry.hasScheme(getSelectedLookAndFeel());
		useEditorScheme.setEnabled(available);
		useEditorScheme.setSelection(available && pendingUseEditorScheme);
	}

	private String getSelectedLookAndFeel() {
		int index = combo.getSelectionIndex();
		return index < 0 || index >= classNames.size() ? null : classNames.get(index);
	}

	private void updateScalePresentation() {
		if (java2dScale == null || flatlafScale == null) {
			return;
		}
		boolean flatLafSelected = isFlatLafSelected();
		flatlafScale.setEnabled(flatLafSelected);
		String java2dValue = getNominalValue(java2dScale.getText(), JAVA2D_SCALE);
		String flatlafValue = getNominalValue(flatlafScale.getText(), FLATLAF_SCALE);
		if (flatLafSelected) {
			if (java2dValue != null && flatlafValue != null) {
				double product = Double.parseDouble(java2dValue) * Double.parseDouble(flatlafValue);
				if (Double.isFinite(product)) {
					scaleSummary.setText("Nominal combined scale: " + java2dValue + " × " + flatlafValue + " = "
							+ formatScale(product) + ". Java2D may round the result on Linux.");
				} else {
					scaleSummary.setText("Nominal combined scale exceeds the representable range.");
				}
			} else {
				scaleSummary.setText("Nominal combined scale: Auto (the runtime chooses one or both factors). Java2D may round fractional values on Linux.");
			}
		} else {
			scaleSummary.setText("Java2D scale: " + (java2dValue == null ? "Auto (runtime default)" : java2dValue)
					+ ". FlatLaf adjustment is inactive for the selected look and feel.");
		}
	}

	private boolean isFlatLafSelected() {
		String className = getSelectedLookAndFeel();
		if (className == null) {
			return false;
		}
		try {
			ClassLoader loader = Display.class.getClassLoader();
			Class<?> flatLaf = Class.forName("com.formdev.flatlaf.FlatLaf", false, loader);
			Class<?> selected = Class.forName(className, false, loader);
			return flatLaf.isAssignableFrom(selected);
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}

	private static String getInitialScale(String key) {
		String saved = ConfigurationScope.INSTANCE.getNode(PREFERENCES_NODE).get(key, null);
		String value = saved == null ? System.getProperty(key) : saved;
		String normalized = normalizeScale(value);
		return normalized == null ? "Auto" : normalized;
	}

	private static String getSystemScaleOrAuto(String key) {
		String normalized = normalizeScale(System.getProperty(key));
		return normalized == null ? "Auto" : normalized;
	}

	private static String getNominalValue(String text, String key) {
		String value = normalizeScale(text);
		if ("Auto".equals(value)) {
			value = normalizeScale(System.getProperty(key));
		}
		return value;
	}

	private static String normalizeScale(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String trimmed = value.trim();
		if ("auto".equalsIgnoreCase(trimmed)) {
			return "Auto";
		}
		try {
			double scale = Double.parseDouble(trimmed);
			return Double.isFinite(scale) && scale > 0 ? formatScale(scale) : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static String formatScale(double scale) {
		return java.math.BigDecimal.valueOf(scale).stripTrailingZeros().toPlainString();
	}

	private static String getStoredLookAndFeel() {
		String value = ConfigurationScope.INSTANCE.getNode(PREFERENCES_NODE).get(LOOK_AND_FEEL, null);
		return value == null || value.isBlank() ? null : value.trim();
	}

	/** Checks through the SWT host bundle's class loader, which sees the SWTSwing fragment and, through its dynamic import, the FlatLaf packages exported by this bundle. */
	private static boolean isAvailable(String className) {
		try {
			Class.forName(className, false, Display.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}

	private static boolean isSWTSwing() {
		return isAvailable("org.eclipse.swt.swtswing.SWT_Swing");
	}
}
