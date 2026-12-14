# SWTSwing development guide

This repository implements Eclipse SWT on top of AWT and Swing. Eclipse imports the repository root as `SWTSwingParent`. The SWT implementation lives one level below it in `SWTSwing/`.

## Where to work

| Path | Responsibility |
| --- | --- |
| `pom.xml` | Maven reactor, Java release, and SWT baseline version |
| `SWTSwing/Eclipse SWT/swing/` | Swing-backed SWT widgets and graphics, including `Display`, `Shell`, and `Control` |
| `SWTSwing/Eclipse SWT PI/swing/` | AWT/Swing peers and the bridge for event dispatch, input, and painting |
| `SWTSwing/Eclipse SWT/common/` and the other `Eclipse SWT …/` trees | Shared SWT classes and implementations for browser, drag and drop, printing, accessibility, and other SWT APIs |
| `SWTSwing/META-INF/MANIFEST.MF` and `SWTSwing/build.properties` | OSGi fragment identity, exports, bundle classpath, and PDE packaging |
| `SWTSwingPreferences/` | Separate PDE plug-in for the **General → Appearance → SWTSwing** preference page |
| `SWTSwingTests/` | Interactive SWT snippets and the snippet launcher |

Check the current worktree before editing. The source trees contain paths with spaces and a mix of line endings. Quote paths and preserve the line endings of files you touch. Keep fixes focused and preserve the public SWT behavior that callers rely on.

## Build and package

Run Maven 3.9.9 or newer from the repository root with JDK 21 or newer. Tycho 5.0.4 builds the bundles against the Eclipse 2026-09 p2 repository; the configured compiler release is Java 21.

```sh
mvn validate
mvn -pl SWTSwing -am -DskipTests package
mvn -pl SWTSwingTests -am -DskipTests package
```

The first command validates the reactor model. The second builds the SWTSwing fragment as a Tycho `eclipse-plugin`, using its manifest and `build.properties` for bundle metadata, source roots, and packaged files. The existing Maven dependency and Ant steps still prepare the SWT compatibility classes and embedded FlatLaf jars.

Use the root POM to check reactor membership. The preferences plug-in is a second Tycho `eclipse-plugin` in the same reactor. `SWTSwingTests` remains a plain Maven JAR for the snippet launcher; its build also requires the SWT snippets checkout described in [README.md](README.md). For IDE changes, check the Java and PDE problem markers for the affected Eclipse projects.

When changing dependencies, source roots, or packaging, check Maven and the Eclipse build path together. PDE uses the project-local `SWTSwing/lib/swt-compat.jar` to resolve compatibility packages, while Tycho includes the compatibility classes generated during the build. Check the actual bundle contents and manifest before diagnosing a packaged run.

## Run and verify

- Use `Eclipse Application (swtswing)` when the launch is available in Eclipse. It runs with the workspace build of the SWT fragment. Restart the launched workbench after rebuilding classes that it already loaded.
- For an installed-Eclipse test, use a separate launch configuration and test workspace. Keep the `org.eclipse.swt` host in the bundle list and select SWTSwing as its platform fragment. The Linux test setup substitutes SWTSwing for the GTK SWT fragment in its own `bundles.info`. Check the active bundle list and the origin of `org.eclipse.swt.widgets.Display` if there is doubt about which artifact loaded.
- The preference page writes the selected Swing LaF to the Eclipse configuration area. SWTSwing reads it when creating the display. Preserve that area when testing persistence through restart.
- For UI changes, reproduce the affected operation in the actual workbench, then repeat it after the fix. For window startup, cover the workspace chooser when applicable. For shutdown, close Eclipse normally and check the new session's log. For a freeze, capture a thread dump while it is still stuck.
- The AWT event dispatch thread and the SWT display thread can participate in the same event flow. When changing dispatch, locking, or disposal, check nested dialogs, background jobs that call `syncExec`, and regular shutdown.
- Report which artifact and launch you tested. Distinguish build results, isolated widget checks, and behavior seen in Eclipse.
