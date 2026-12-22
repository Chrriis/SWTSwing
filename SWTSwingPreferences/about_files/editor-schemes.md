# Bundled editor schemes

The FlatLaf IntelliJ theme bundle contains 46 theme JSON files. Forty-four declare an
`editorScheme` reference, representing 42 distinct references. The table below records
the upstream declaration for every theme JSON and the matching look-and-feel class.
Only rows marked **bundled** are registered by `EditorSchemeRegistry`; other themes keep
Eclipse's existing editor colors and their preference checkbox stays disabled.

## Redistribution terms and source files

- **Dracula** — `schemes/Dracula.xml` is copied from
  [dracula/jetbrains](https://github.com/dracula/jetbrains), revision
  `8498ba7de549244b4307b30abc8ae0c26d270c38`, source
  `src/main/resources/themes/Dracula.xml`. It is distributed under the MIT license;
  the full notice is in `Dracula-MIT.txt`. This XML is the exact `/themes/Dracula.xml`
  reference declared by `FlatDraculaIJTheme`.
- **Darcula, IntelliJ Light, High contrast** — copied from IntelliJ IDEA Community
  sources. `Darcula.xml` comes from the `platform/tools/idea` source mirror at
  `android.googlesource.com`, revision `9b5d02ac8c92b1e71523cc15cb3d168d57fbd898`,
  path `colorSchemes/src/colorSchemes/Darcula.xml`. `IntelliJLight.xml` and
  `HighContrast.xml` come from JetBrains' `intellij-community`, revision
  `40988a74498f5e5dbdd981cf0d52999a7b734eac`, paths
  `platform/platform-resources/src/themes/Light.xml` and
  `platform/platform-resources/src/themes/highContrastScheme.xml`. The source project
  identifies its open-source code as Apache License 2.0; the license text and IntelliJ
  notices are included as `Apache-2.0.txt` and `NOTICE-IntelliJ.txt`.
- **Inheritance** — Dracula and High contrast name Darcula as their parent. Darcula
  and IntelliJ Light name the IDE's built-in `Default` scheme as parent; that IDE
  baseline is not copied. The adapter applies attributes present in the bundled
  schemes and leaves unspecified editor settings at their Eclipse values.

## Runtime preference behavior

Scheme colors temporarily override both default and explicitly saved Eclipse editor colors
while the option is enabled. The adapter restores saved values when a JFace preference dialog
opens, before its preference stores can be saved, and reapplies the scheme after the dialog
closes. It also restores saved values before workbench shutdown. This keeps scheme-generated
colors out of the workspace preference store and leaves saved Eclipse colors ready for use
when the option is disabled. The public Eclipse/JDT color APIs do not expose independent caret
or Java-number color keys, so those token categories use the editor foreground/default color
unless a product supplies a separate caret key.

The JetBrains theme package's other XML references were inventoried below but are not
bundled here. Their matching sources and redistribution terms were not established in
this implementation, so the preference page correctly leaves their editor colors under
Eclipse control.

## FlatLaf theme JSON inventory

| Theme JSON | Look-and-feel class | `editorScheme` reference | Status |
|---|---|---|---|
| `com/formdev/flatlaf/intellijthemes/themes/Carbon.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatCarbonIJTheme` | `/themes/Carbon.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Cobalt_2.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatCobalt2IJTheme` | `/Cobalt_2.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Cyan.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatCyanLightIJTheme` | `/themes/cyanScheme.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/DarkFlatTheme.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatDarkFlatIJTheme` | `—` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/DarkPurple.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatDarkPurpleIJTheme` | `/themes/darkPurpleScheme.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Dracula.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatDraculaIJTheme` | `/themes/Dracula.xml` | bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Gradianto_Nature_Green.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatGradiantoNatureGreenIJTheme` | `/Gradianto_Nature_Green.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Gradianto_dark_fuchsia.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatGradiantoDarkFuchsiaIJTheme` | `/Gradianto_dark_fuchsia.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Gradianto_deep_ocean.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatGradiantoDeepOceanIJTheme` | `/Gradianto_deep_ocean.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Gradianto_midnight_blue.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatGradiantoMidnightBlueIJTheme` | `/Gradianto_midnight_blue.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Gray.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatGrayIJTheme` | `/themes/grayScheme.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/HiberbeeDark.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatHiberbeeDarkIJTheme` | `Hiberbee Dark` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/HighContrast.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatHighContrastIJTheme` | `High contrast` | bundled |
| `com/formdev/flatlaf/intellijthemes/themes/LightFlatTheme.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatLightFlatIJTheme` | `—` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/MaterialTheme.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatMaterialDesignDarkIJTheme` | `/Material Theme.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Monocai.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatMonocaiIJTheme` | `/themes/Monocai.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Monokai_Pro.default.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatMonokaiProIJTheme` | `/schemes/default.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/SolarizedDark.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatSolarizedDarkIJTheme` | `/editor/SolarizedDark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/SolarizedLight.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatSolarizedLightIJTheme` | `/editor/SolarizedLight.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Spacegray.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatSpacegrayIJTheme` | `/themes/Spacegray.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/Xcode-Dark.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatXcodeDarkIJTheme` | `/Xcode-Dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/arc-theme-orange.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatArcOrangeIJTheme` | `/arc-theme-light.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/arc-theme.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatArcIJTheme` | `/arc-theme-light.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/arc_theme_dark.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatArcDarkIJTheme` | `/arc-theme-dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/arc_theme_dark_orange.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatArcDarkOrangeIJTheme` | `/arc-theme-dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/gruvbox_dark_hard.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatGruvboxDarkHardIJTheme` | `/gruvbox_dark_hard.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/nord.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatNordIJTheme` | `/themes/nord.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/one_dark.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatOneDarkIJTheme` | `/themes/one_dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/vuesion_theme.theme.json` | `com.formdev.flatlaf.intellijthemes.FlatVuesionIJTheme` | `/META-INF/vuesion_theme.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Arc Dark.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTArcDarkIJTheme` | `colors/Arc Dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Atom One Dark.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTAtomOneDarkIJTheme` | `colors/Atom One Dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Atom One Light.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTAtomOneLightIJTheme` | `colors/Atom One Light.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Dracula.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTDraculaIJTheme` | `colors/Dracula.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/GitHub Dark.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTGitHubDarkIJTheme` | `colors/GitHub Dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/GitHub.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTGitHubIJTheme` | `colors/GitHub.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Light Owl.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTLightOwlIJTheme` | `colors/Light Owl.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Material Darker.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialDarkerIJTheme` | `colors/Material Darker.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Material Deep Ocean.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialDeepOceanIJTheme` | `colors/Material Deep Ocean.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Material Lighter.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialLighterIJTheme` | `colors/Material Lighter.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Material Oceanic.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialOceanicIJTheme` | `colors/Material Oceanic.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Material Palenight.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMaterialPalenightIJTheme` | `colors/Material Palenight.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Monokai Pro.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMonokaiProIJTheme` | `colors/Monokai Pro.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Moonlight.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTMoonlightIJTheme` | `colors/Moonlight.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Night Owl.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTNightOwlIJTheme` | `colors/Night Owl.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Solarized Dark.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTSolarizedDarkIJTheme` | `colors/Solarized Dark.xml` | not bundled |
| `com/formdev/flatlaf/intellijthemes/themes/material-theme-ui-lite/Solarized Light.theme.json` | `com.formdev.flatlaf.intellijthemes.materialthemeuilite.FlatMTSolarizedLightIJTheme` | `colors/Solarized Light.xml` | not bundled |

## Additional FlatLaf schemes

| Look-and-feel class | Scheme | Status |
|---|---|---|
| `com.formdev.flatlaf.FlatIntelliJLaf` | `IntelliJ Light` | bundled |
| `com.formdev.flatlaf.FlatDarculaLaf` | `Darcula` | bundled |
