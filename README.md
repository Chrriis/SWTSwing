SWTSwing
========

![image](https://github.com/user-attachments/assets/4f46ed16-c2ee-488b-b65b-87d90ae5d34b)

SWTSwing is a port of the [SWT toolkit](https://www.eclipse.org/swt/) to run on Swing.

Here is an example of Eclipse, running on Swing, with the excellent [FlatLaf](https://www.formdev.com/flatlaf/) look and feel:
![image](https://github.com/user-attachments/assets/0fd358b0-1163-4f4e-a566-94e49952a1d4)

Is it bug-free? No. Will it solve your problem? Probably not. But it is cool.

Running Eclipse on Swing 
========================

- Download [eclipse-SDK-4.20-win32-x86_64.zip](https://archive.eclipse.org/eclipse/downloads/drops4/R-4.20-202106111600/download.php?dropFile=eclipse-SDK-4.20-win32-x86_64.zip)
- Go to the "eclipse-SDK-4.20"\plugins folder, move these 2 plugins to the parent folder:
  - org.eclipse.e4.ui.swt.win32_1.1.0.v20201119-1132.jar
  - org.eclipse.swt.win32.win32.x86_64_3.116.100.v20210602-2209.jar
- Copy SWTSwing.jar to <eclipse-SDK-4.20>.
- Run the following command:
<pre>jdk_11\java.exe -Dosgi.parentClassloader=app -cp SWTSwing.jar;plugins\org.eclipse.equinox.launcher_1.6.200.v20210416-2027.jar org.eclipse.swt.widgets.Display org.eclipse.core.launcher.Main</pre>

- If you want to run Eclipse with the FlatLaf look and feel, place the flatlaf.jar in <eclipse-SDK-4.20> and run:
<pre>jdk_11\java.exe -Dswt.swing.laf=com.formdev.flatlaf.FlatLightLaf -Dosgi.parentClassloader=app -cp SWTSwing.jar;flatlaf.jar;plugins\org.eclipse.equinox.launcher_1.6.200.v20210416-2027.jar org.eclipse.swt.widgets.Display org.eclipse.core.launcher.Main</pre>

Contributing 
============

You're encouraged to contribute to SWTSwing. Fork the code from [github.com/Chrriis/SWTSwing](https://github.com/Chrriis/SWTSwing) and submit pull requests.

License
=======

This library is provided under the Eclipse Public License, version 2.0.

The preferences plug-in contains FlatLaf (Apache License 2.0) and themes and editor schemes by other authors. Their licenses are in [SWTSwingPreferences/about_files](SWTSwingPreferences/about_files). Eclipse shows them under **Help > About > Installation Details > Plug-ins > Legal Info**.

Tycho build
===========

Use JDK 21 or newer and Maven 3.9.9 or newer (required by Tycho 5.0.4). The bundles resolve against the Eclipse 2026-09 p2 repository. From the repository root, build the Swing SWT fragment with:

```sh
mvn -pl SWTSwing -am -DskipTests package
```

Tycho writes the fragment bundle to `SWTSwing/target/org.eclipse.swt.gtk.linux.x86_64-3.135.0-SNAPSHOT.jar`. The bundle is built with the qualifier of the native GTK fragment (`swt.replacement.qualifier`), so its `Bundle-Version` is `3.135.0.v20260819-1952`.

Replacing the native SWT fragment
---------------------------------

SWTSwing takes the place of the native SWT fragment (GTK or Win32) instead of defining its own windowing system. The package phase writes drop-in replacements with the exact bundle name and version of the native fragments:

```
SWTSwing/target/replacement/org.eclipse.swt.gtk.linux.x86_64_3.135.0.v20260819-1952.jar
SWTSwing/target/replacement/org.eclipse.swt.win32.win32.x86_64_3.135.0.v20260819-1952.jar
```

To run an installed Eclipse on Swing, overwrite the file of the same name in its `plugins/` folder. No change to `eclipse.ini`, `bundles.info` or the launch arguments (no `-ws swing`) is needed. Keep a copy of the original jar to switch back.

The version must match the native fragment of the target installation (see its `plugins/` folder or `configuration/org.eclipse.equinox.simpleconfigurator/bundles.info`), because the `org.eclipse.swt` host requires its native fragment in that exact version. The default matches Eclipse 2026-09; for another installation pass it on the command line:

```sh
mvn -pl SWTSwing -am -DskipTests package -Dswt.replacement.version=3.135.0.v20260819-1952
```

`SWT.getPlatform()` still returns `swing`, while `osgi.ws` stays `gtk` or `win32`.

Installing with the script (Linux)
----------------------------------

Close Eclipse and run the script with the Eclipse directory, as your normal user:

```sh
./install.sh /opt/eclipse/2026-09
```

It runs Maven if the bundles are missing or older than their sources, and uses `sudo` if the Eclipse directory is not writable. It saves the original SWT plug-in in the Eclipse directory, installs the SWTSwing fragment in `plugins/` and the preferences plug-in in `dropins/`, and runs `eclipse -clean -initialize`. Then start Eclipse once as your normal user with `-clean`. To go back, run `./uninstall.sh /opt/eclipse/2026-09` and again start Eclipse once with `-clean`.

Installing the preferences plug-in
----------------------------------

Build it with `mvn -pl SWTSwing,SWTSwingPreferences -am -DskipTests package`. To update an installation, delete the old `org.eclipse.swt.swing.preferences*.jar` from its `dropins/` folder and copy the newest jar from `SWTSwingPreferences/target/` there. Do not overwrite the old file: Eclipse only checks the folder for added and removed files, and would keep using the cached manifest and `plugin.xml`.

Eclipse theming and editor colors
---------------------------------

The Eclipse light and dark themes set fixed colors on most widgets, which would hide the Swing look and feel. The SWTSwing preferences plug-in therefore replaces the active Eclipse light or dark theme with one that leaves widget colors to the look and feel. The brightness of the look and feel decides whether the light or the dark Eclipse editor and syntax colors are used. If theming is disabled in **General > Appearance**, a dark look and feel still gets the dark editor colors.

To use the unmodified Eclipse themes, clear **Adapt Eclipse theme and editor colors to the look and feel** in **General > Appearance > SWTSwing** and restart.

SWT snippet launcher
--------------------

The snippet sources are in the [Eclipse SWT source repository](https://github.com/eclipse-platform/eclipse.platform.swt/tree/R4_41/examples/org.eclipse.swt.snippets). For the SWT 3.135.0 baseline used here, check out the Eclipse 4.41 release tag in a sibling directory:

```sh
git clone --branch R4_41 --depth 1 --filter=blob:none --sparse \
  https://github.com/eclipse-platform/eclipse.platform.swt.git ../eclipse.platform.swt
git -C ../eclipse.platform.swt sparse-checkout set examples/org.eclipse.swt.snippets
```

Build and run the launcher from the SWTSwing repository root:

```sh
mvn -pl SWTSwingTests -am -DskipTests package
java -jar SWTSwingTests/target/SWTSwingSnippetLauncher.jar
```

If the SWT sources are elsewhere, pass `-Dswt.snippets.directory=/path/to/examples/org.eclipse.swt.snippets` to Maven. The build compiles the official sources, includes them for **View Source**, and places the matching `SWTSwing.jar` alongside the launcher JAR. The build uses the upstream Win32 SWT API to compile the snippets, including the OLE examples. At runtime, choose **SWTSwing** or supply a matching platform SWT JAR under **Native SWT**. Platform-specific snippets still depend on the selected runtime. The four OpenGL examples excluded by the upstream Win32 build are available as source only.
