# SWTSwing look and feel, DPI, and editor colors

**Status:** Awaiting user approval  
**Date:** 2026-12-11

## Goal

Make SWTSwing feel coherent inside the Eclipse workbench:

- Swing look and feels, including FlatLaf and its IntelliJ themes, style the SWTSwing controls.
- The user does not need DPI-related JVM arguments in an Eclipse launch configuration.
- The user configures the Java2D base scale and FlatLaf adjustment in SWTSwing preferences, without adding JVM arguments.
- SWTSwing control fonts use Linux desktop font settings when available, with AWT system-look-and-feel fallback.
- Code editors use a readable monospaced default font and use the selected FlatLaf theme's syntax palette where a supported Eclipse editor adapter exists.
- A selected look and feel can be applied immediately to all open SWTSwing windows. Scale settings and editor-scheme overlays take effect after restart.

Eclipse workbench CSS themes are outside scope.

## Findings that shape the design

- `Display` calls `Utils.initializeProperties()` before its first `Toolkit` access. SWTSwing can read saved scale values there and set Java system properties before AWT initializes. The selected look and feel is installed later, in the `Display` constructor. On this Linux/OpenJDK 25 setup, the AWT system look and feel is Metal and reports `Dialog` bold 12, while the desktop setting reports `Noto Sans 10`; SWTSwing reads the optional `gsettings` font setting and never uses GTK to derive scale.
- `Display.getSystemFont()` currently returns `UIManager.getFont("Label.font")`. After FlatLaf is installed this is a proportional, look-and-feel-specific font. `Device.getDPI_()` uses AWT's screen resolution, and SWT point fonts are converted to AWT pixel sizes using that value.
- SWT editor text is rendered through SWT/JFace style ranges. A Swing look and feel cannot recolor syntax tokens by itself; the editor's syntax provider must map the selected scheme to that editor's color categories.
- The FlatLaf IntelliJ themes JAR has 46 UI themes and 42 distinct `editorScheme` references, but it does not contain the referenced editor scheme files. The UI theme and editor scheme are separate inputs. FlatLaf's theme loader does not apply the editor schemes.
- The user reported that `-Dsun.java2d.uiScale=2.0 -Dflatlaf.uiScale=0.75` looks good. FlatLaf applies its custom factor on top of Java's system factor on Java 9+, so the nominal combined scale is `2.0 × 0.75 = 1.5`. Java2D may quantize fractional values on Linux; use a 2.0 Java2D base with a 0.875 FlatLaf factor for a nominal 175% FlatLaf scale.

## Proposed design

### 1. One SWTSwing appearance preference page

Keep the existing Swing look and feel selector. Add a `Use editor scheme from selected look and feel` checkbox beside it. Enable and check it by default when the selected look and feel has a bundled, usable editor scheme; persist the user's toggle. When the selected look and feel has no usable editor scheme, disable and clear the checkbox. Switching the look and feel updates the checkbox availability. Checked means apply the mapped LaF scheme; unchecked means keep Eclipse editor colors.

Add two scale fields:

- `Java2D scale` controls `sun.java2d.uiScale` and accepts `Auto` or a numeric factor. `Auto` preserves an explicit JVM argument; if none exists, Java chooses its platform default.
- `FlatLaf adjustment` controls `flatlaf.uiScale` and accepts `Auto` or a numeric factor. `Auto` preserves an explicit JVM argument; if none exists, FlatLaf chooses its default. Disable this field when the selected LaF is not FlatLaf.

Show the nominal combined factor as Java2D scale × FlatLaf adjustment, e.g. `2.0 × 0.75 = 1.5`. Label it as nominal because Java2D may quantize values on a given runtime. Store both values in the existing configuration-scope preference node. These are process-wide settings applied to every display; no monitor detection or per-monitor overrides are part of this design.

### 2. DPI and fonts are initialized by SWTSwing

Apply both saved scale values from `Utils.initializeProperties()` before the first AWT toolkit access.

- `sun.java2d.uiScale` controls Java2D rendering scale for the process. `Auto` leaves the property unchanged, preserving a JVM argument if present and otherwise letting Java choose its platform behavior.
- On Java 9+, FlatLaf applies `flatlaf.uiScale` as an additional user scale on top of Java's system scale. It scales FlatLaf metrics and fonts; it does not replace Java2D scaling.
- Display the nominal product, but make clear that the Java2D factor may be rounded or interpreted differently by the runtime. On the user's current setup, `2.0 × 0.75` is the known-good pair.
- Preserve explicitly supplied VM properties when the corresponding preference remains `Auto`. Once a preference value is saved, it overrides the launch argument and can be changed without editing the run configuration. Remove the old launch arguments after verifying the preference-driven startup.
- Before installing the selected look and feel, read Linux desktop font settings from the optional `gsettings` command. Use that family and point size as the SWT system font and FlatLaf base font; on other systems or when unavailable, query AWT's system look and feel.
- For the Eclipse text editor font only, use a monospaced family at the detected desktop text size when the editor is using its inherited default. Keep an explicit Eclipse editor-font choice intact.
- If neither desktop settings nor the AWT system look and feel exposes a font, use AWT's logical `Dialog` font.

The SWT public API coordinates and font metrics must remain consistent with the Java2D scale. The implementation will avoid applying the same scale twice to SWT point-font conversion.

### 3. FlatLaf editor palette adapter

Add an editor-color layer that is separate from the SWTSwing SWT fragment, so the low-level SWT bundle does not gain a dependency on JDT or a particular editor plug-in.

- Bundle redistribution-safe IntelliJ editor scheme XML resources for the FlatLaf themes that reference them. Keep a small registry from the installed look-and-feel class/theme to its corresponding editor scheme.
- For themes with no scheme reference, or whose referenced scheme cannot be bundled, leave the editor's existing Eclipse colors in effect. These are configured per editor and per syntax category, so the Java editor keeps its Java syntax-color preferences and other editors keep their own configured palettes.
- Map scheme attributes into Eclipse editor categories. The first adapter covers base text, background, caret, and selection in the JFace default text editor, plus Java token categories in the bundled Eclipse Java editor: comments, keywords, strings, numbers, types, annotations, and documentation.
- Keep Eclipse tokenization and semantic analysis unchanged. The adapter changes colors and style attributes only; the rendered token categories can differ from IntelliJ because Eclipse and IntelliJ use different parsers and semantic categories.
- When the checkbox is enabled, apply the mapped IntelliJ scheme as a runtime overlay before editors are opened. When it is disabled, do not install an overlay. Never write generated colors into the user's persisted Eclipse workspace preferences. When SWTSwing is not active, Eclipse's saved preferences remain in effect.
- Define the adapter boundary so additional installed editors can provide mappings without changing the SWT fragment. Editors with no adapter retain their own syntax colors.

### 4. Look-and-feel lifecycle

Apply a look-and-feel change immediately by setting the Swing UIManager look and feel on the SWT display thread, then refreshing every displayable AWT window. Changes to scale values and editor-scheme overlays still require a restart. If a LaF change also changes an enabled editor scheme, apply the LaF now and offer a restart for the editor colors.

### 5. Error handling and fallback behavior

- An unreadable, unknown, or unavailable scheme disables and clears the checkbox and leaves the editor's existing Eclipse color preferences in effect.
- If `gsettings` is absent, times out, or returns no font, fall back to the AWT system-look-and-feel font, then logical `Dialog`; the editor default remains monospaced.
- If a scale field contains an invalid value, ignore that preference and preserve the JVM value; never prevent Eclipse startup.
- If the editor adapter bundle is absent, SWTSwing controls and DPI/font behavior still work, while Eclipse editors retain their own colors.

## Alternatives considered

1. **Derive a syntax palette from FlatLaf UI colors when no editor scheme exists.** This would impose generated colors where the user already has Eclipse editor preferences. Rejected; preserve those Eclipse preferences instead.
2. **Set a new JVM argument in the run configuration.** This is easy to prototype, but makes every installation depend on launch-specific flags and cannot be managed from SWTSwing preferences. Rejected.
3. **Change Eclipse workbench CSS/theme support.** This would style Eclipse-owned SWT/JFace parts but is not required for this request. Out of scope.
4. **Replace Eclipse's editor widgets with Swing editor components.** This would bypass SWT/JFace editor integrations and is disproportionate. Rejected.

## Acceptance criteria

- The Eclipse Application starts without DPI-related `-D` arguments in its run configuration after scale values are saved in SWTSwing preferences.
- The preference page edits both Java2D and FlatLaf values and shows their nominal product. Saving `2.0` and `0.75` reproduces the user's reported preferred pair; saving `2.0` and `0.875` requests a nominal 175% FlatLaf scale.
- The page explains that the values are process-wide and Java2D may quantize scale values on Linux.
- FlatLaf Light, Dark, and IntelliJ theme variants can restyle all open SWTSwing controls immediately; new controls use the selected LaF.
- SWTSwing system fonts use the configured Linux desktop family and size when available, otherwise the AWT system-look-and-feel font; the default Java editor font is monospaced at a matching text size; an explicitly selected editor font is preserved.
- For a theme with a bundled scheme, the checkbox is enabled and checked by default; toggling it selects between the mapped LaF scheme and saved Eclipse colors. For a theme without a usable scheme, the checkbox is disabled and unchecked, and Eclipse colors remain active. Saved preferences are not modified.
- Editor text, caret, selection, and SWT widget geometry remain aligned with both configured scale values after restart.
- When running without SWTSwing, persisted Eclipse editor colors and fonts are unchanged.
- Build/package output and PDE problem markers are checked, then behavior is checked in the actual `Eclipse Application (swtswing)` launch. Build evidence and live visual evidence are reported separately.

## Sources

- [FlatLaf system scale properties](https://github.com/JFormDesigner/FlatLaf/blob/main/flatlaf-core/src/main/java/com/formdev/flatlaf/FlatSystemProperties.java)
- [FlatLaf IntelliJ theme format](https://plugins.jetbrains.com/docs/intellij/themes.html)
- [JetBrains editor color schemes](https://www.jetbrains.com/help/idea/configuring-colors-and-fonts.html)
- [Eclipse JDT syntax coloring preferences](https://help.eclipse.org/latest/topic/org.eclipse.jdt.doc.user/reference/preferences/java/editor/ref-preferences-syntax-coloring.htm)
- [Java 2D scale properties](https://docs.oracle.com/en/java/javase/21/troubleshoot/java-2d-properties.html)
