# SWTSwing Appearance Integration Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task.

**Goal:** Put FlatLaf scaling, SWT font defaults, and editor-scheme selection under SWTSwing preferences while preserving Eclipse's saved editor preferences.

**Architecture:** `SWTSwingPreferences` owns the appearance controls and configuration-scope values. `Utils.initializeProperties()` applies explicit scale preferences before AWT initializes. The SWT fragment captures the platform font before installing the selected LaF. An editor adapter in the preferences bundle loads bundled IntelliJ scheme data and applies a reversible runtime color overlay to JFace/JDT editors.

**Tech Stack:** Java 21, Eclipse SWT 3.135.0, OSGi/PDE, JFace, JDT UI, FlatLaf 3.8.

**Spec:** `docs/superpowers/specs/2026-12-11-swtswing-laf-dpi-editor-design.md`

## Global Constraints

- Keep Java compiler release at 21, SWT baseline at 3.135.0, and FlatLaf at 3.8.
- Keep scaling in the existing AWT properties; never derive scale from GTK. On Linux, read the configured UI font through the optional `gsettings` command, then fall back to the AWT system look and feel.
- `Auto` preserves an explicit JVM property; without one, leave the property unset for runtime defaults.
- Scale properties are process-wide. Show their nominal product and explain possible Java2D quantization.
- Store settings in configuration scope node `org.eclipse.swt.swing.preferences`.
- A scheme checkbox is enabled only when a corresponding scheme resource is bundled and usable; otherwise it is disabled and unchecked.
- Never persist scheme-generated editor colors into workspace preferences.
- Preserve the existing modified and untracked worktree files; touch only paths listed below.
- Do not commit unless the user asks.

## Review Focus

- `Auto` with an explicit JVM flag versus no JVM flag: preserve the first, use runtime defaults for the second.
- Invalid and fractional scale inputs: keep Eclipse startup safe and label calculated scale as nominal.
- Non-FlatLaf selection: disable only the FlatLaf adjustment field; keep Java2D scale available.
- Unknown/missing `.icls` resources: disable the editor-scheme checkbox and leave Eclipse colors active.
- Scheme overlay lifecycle: restore the user's original colors before preference persistence or workbench shutdown.

---

### Task 1: Preference-backed scale properties

**Files:**
- Modify: `SWTSwing/Eclipse SWT PI/swing/org/eclipse/swt/internal/swing/Utils.java`
- Modify: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/SWTSwingPreferencePage.java`

**Interfaces:**
- Configuration keys: `sun.java2d.uiScale` and `flatlaf.uiScale` in the existing configuration-scope node.
- Add private helper in `Utils`: `applyScalePreference(Properties prefs, String key)`. For value `auto`, leave the JVM property untouched; for a valid positive finite numeric factor, call `System.setProperty(key, value)`; for invalid data, leave the JVM value untouched.
- `Utils.initializeProperties()` applies both keys before `Display` first calls `Toolkit.getDefaultToolkit()`.

- [ ] Add Java2D and FlatLaf scale fields to the preference page. Initialize from saved values, then explicit JVM properties, then `Auto`.
- [ ] Enable the FlatLaf field only when the selected look and feel is a `FlatLaf` subclass; keep the Java2D field active for every LaF.
- [ ] Save LaF and both scale settings together. Remove the current early return that skips saving scale values when LaF did not change. `Auto` preserves any supplied JVM value; absent a JVM value it leaves the property unset.
- [ ] Show the nominal product, e.g. `2.0 × 0.75 = 1.5`; validate user input without failing workbench startup.
- [ ] Apply LaF-only changes immediately to open Swing-backed SWT windows. Offer a restart only for changed scale or editor-scheme settings.
- [ ] Build-check: run `mvn validate` and `mvn -pl SWTSwing -am package`; verify the page compiles in the PDE workspace.

### Task 2: Platform font baseline and editor text font

**Files:**
- Modify: `SWTSwing/Eclipse SWT PI/swing/org/eclipse/swt/internal/swing/LookAndFeelUtils.java`
- Modify: `SWTSwing/Eclipse SWT PI/swing/org/eclipse/swt/internal/swing/Utils.java`
- Modify: `SWTSwingPreferences/plugin.xml`
- Create: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/SWTSwingFontStartup.java`

**Interfaces:**
- Add `LookAndFeelUtils.setSystemFont(java.awt.Font)`; on Linux capture the desktop font from `gsettings` when available, otherwise use the AWT system look-and-feel font, then logical `Dialog` as the final fallback.
- `SWTSwingFontStartup implements IStartup`; it changes `JFaceResources.TEXT_FONT` only when the current font matches SWTSwing's inherited system font, using family `Monospaced` and the same point height.

- [ ] Capture Linux desktop font from `gsettings` before installing the selected LaF; fall back to the AWT system look-and-feel label font.
- [ ] Install the captured font as FlatLaf's `defaultFont` before any workbench controls are created.
- [ ] Register early font initialization in `plugin.xml`; preserve a distinct user-selected JFace text font.
- [ ] Verify SWT system controls use the captured family/size and Java editor text uses the monospaced inherited default; verify explicit editor font remains unchanged.
- [ ] Run `mvn -pl SWTSwing -am package` and check PDE problem markers for modified projects.

### Task 3: Scheme inventory, resources, and preference checkbox

**Files:**
- Modify: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/SWTSwingPreferencePage.java`
- Modify: `SWTSwingPreferences/build.properties`
- Create: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/EditorSchemeRegistry.java`
- Create: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/schemes/` resources
- Create: `SWTSwingPreferences/licenses/editor-schemes.md`

**Interfaces:**
- `EditorSchemeRegistry.hasScheme(String lafClassName) -> boolean`
- `EditorSchemeRegistry.load(String lafClassName) -> Optional<EditorScheme>`
- Preference key: `useEditorScheme`; default `true` when a usable scheme exists.

- [ ] Inventory all `editorScheme` references from the 46 bundled FlatLaf theme JSON files and map each FlatLaf class to its referenced scheme name/path.
- [ ] Obtain matching XML scheme resources from their upstream theme packages. Bundle only resources with redistribution terms recorded in `licenses/editor-schemes.md`; leave unavailable/unlicensed schemes unregistered.
- [ ] Add `Use editor scheme from selected look and feel` checkbox beside LaF selection. Keep it enabled and checked by default for registered schemes. On a LaF change, disable and clear it if no usable resource exists; restore its saved state when returning to a supported LaF.
- [ ] Persist LaF and checkbox state in the configuration-scope preference node. Update checkbox availability immediately when the LaF combo changes.
- [ ] Check packaging includes scheme resources and that the FlatLaf theme bundle remains available through the SWT host class loader.

### Task 4: Runtime Eclipse editor color adapter

**Files:**
- Modify: `SWTSwingPreferences/META-INF/MANIFEST.MF`
- Modify: `SWTSwingPreferences/plugin.xml`
- Create: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/EditorScheme.java`
- Create: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/EditorColorOverlay.java`
- Create: `SWTSwingPreferences/src/org/eclipse/swt/swing/preferences/EditorColorStartup.java`

**Interfaces:**
- `EditorScheme` exposes scheme background/foreground, caret, selection, and named token attributes parsed from XML, including parent-scheme inheritance.
- `EditorColorOverlay.apply(EditorScheme)` applies temporary values to `EditorsUI.getPreferenceStore()` and `JavaUI.getPreferenceStore()`; `restore()` returns every modified key to its captured value.
- `EditorColorStartup implements IStartup, IWorkbenchListener`; apply only when SWTSwing is active and the scheme checkbox is checked; restore on workbench pre-shutdown.

- [ ] Add optional JDT UI bundle resolution so non-Java Eclipse installations can still load SWTSwing preferences.
- [ ] Parse scheme XML with external entities disabled; resolve registered parent schemes; ignore unsupported attributes safely.
- [ ] Map editor foreground/background, caret, selection, comments, keywords, strings, numbers, types, annotations, and Javadoc categories to JFace and public `IJavaColorConstants` keys.
- [ ] Snapshot original preference-store values before overlay and restore them before workbench shutdown. Do not call preference-save APIs for generated values.
- [ ] If checkbox is off, resource missing, parsing fails, or JDT UI is unavailable, install no overlay and leave Eclipse colors unchanged.
- [ ] Verify a supported theme toggles between scheme colors and saved Eclipse colors; verify unsupported themes show disabled/unchecked checkbox.

### Task 5: Integrated launch and packaging check

**Files:**
- No additional source files; inspect the built fragment and the `Eclipse Application (swtswing)` launch.

- [ ] Run `mvn validate` and `mvn -pl SWTSwing -am package`; inspect `SWTSwing/target/SWTSwing.jar` for the expected manifest, FlatLaf jars, and scheme resources.
- [ ] Build the PDE preference project and check Java/PDE problem markers.
- [ ] In `Eclipse Application (swtswing)`, verify startup from saved scale preferences without DPI VM arguments; check `2.0 × 0.75`, `2.0 × 0.875`, and `Auto` with/without explicit JVM properties.
- [ ] Verify immediate LaF refresh across open windows, font baseline, Java editor syntax colors, checkbox state for supported/unsupported LaFs, restart persistence for scale and editor schemes, and unchanged Eclipse colors when the checkbox is off.
- [ ] Report Maven packaging, PDE build, and visible workbench results separately.
