/*
 * Christopher Deckers (chrriis@nextencia.net)
 * http://www.nextencia.net
 * 
 * See the file "readme.txt" for information on usage and redistribution of
 * this file, and for a DISCLAIMER OF ALL WARRANTIES.
 */
package org.eclipse.swt.internal.swing;

import java.awt.AWTEvent;
import java.awt.Canvas;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Font;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.dnd.DnDConstants;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;

import org.eclipse.swt.custom.StackLayout;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Layout;
import org.eclipse.swt.widgets.Shell;

/**
 * General util methods.
 * @version 1.0 2005.03.18
 * @author Christopher Deckers (chrriis@nextencia.net)
 */
public class Utils {

	protected Utils() {}

	protected static final String LIGHTPOPUPS_PROPERTY = "swt.swing.lightpopups";
	protected static final String LOOK_AND_FEEL_PROPERTY = "swt.swing.laf";
	protected static final String LOOK_AND_FEEL_DARK_THEME_PROPERTY = "swt.swing.laf.dark";
	protected static final String LOOK_AND_FEEL_DECORATED_PROPERTY = "swt.swing.laf.decorated";
	protected static final String DEFAULT_ARROW_BUTTONS_PROPERTY = "swt.swing.defaultarrowbuttons";
	protected static final String APPLEMENUBAR_PROPERTY = "apple.laf.useScreenMenuBar";

	/**
	 * Preference node and key written by the SWTSwing preferences plug-in into the configuration scope
	 * (General > Appearance > SWTSwing). The look and feel is installed when the Display is created,
	 * before any plug-in is started, so the file is read directly. A stored value overrides
	 * {@value #LOOK_AND_FEEL_PROPERTY}.
	 */
	private static final String PREFERENCES_NODE = "org.eclipse.swt.swing.preferences";
	private static final String LOOK_AND_FEEL_PREFERENCE = "lookAndFeel";
	private static final String JAVA2D_SCALE_PREFERENCE = "sun.java2d.uiScale";
	private static final String FLATLAF_SCALE_PREFERENCE = "flatlaf.uiScale";
	private static boolean systemFontCaptured;

	public static final String SWTSwingGraphics2DClientProperty = "SWTSwingGraphics2DClientProperty";

	public static boolean isLightweightPopups() {
		return "true".equals(System.getProperty(LIGHTPOPUPS_PROPERTY));
	}

	public static void initializeProperties() {
		// Specific Sun property to prevent heavyweight components from erasing their background.
		// Used to enhance visual appearance of the tracker.
		System.setProperty("sun.awt.noerasebackground", "true");
		System.setProperty("awt.dnd.drag.threshold", "1");
		if(System.getProperty(APPLEMENUBAR_PROPERTY) == null) {
			System.setProperty(APPLEMENUBAR_PROPERTY, "true");
		}
		Properties preferences = readConfigurationPreferences();
		applyScalePreference(preferences, JAVA2D_SCALE_PREFERENCE);
		applyScalePreference(preferences, FLATLAF_SCALE_PREFERENCE);
	}

	protected static String getLookAndFeel() {
		String lafName = readLookAndFeelPreference();
		return lafName != null? lafName: System.getProperty(LOOK_AND_FEEL_PROPERTY);
	}

	/**
	 * @return the look and feel stored in the configuration area, or null if none is stored or it cannot be read.
	 */
	private static String readLookAndFeelPreference() {
		String lafName = readConfigurationPreferences().getProperty(LOOK_AND_FEEL_PREFERENCE);
		return lafName == null || lafName.isBlank()? null: lafName.trim();
	}

	/**
	 * Reads the preferences written in the configuration area before the workbench is available.
	 */
	private static Properties readConfigurationPreferences() {
		Properties preferences = new Properties();
		String configurationArea = System.getProperty("osgi.configuration.area");
		if(configurationArea == null || !configurationArea.startsWith("file:")) {
			return preferences;
		}
		try {
			// The area is a file URL whose spaces are usually not encoded.
			File directory = new File(URI.create(configurationArea.replace(" ", "%20")));
			File file = new File(directory, ".settings/" + PREFERENCES_NODE + ".prefs");
			if(file.isFile()) {
				try(InputStream in = new FileInputStream(file)) {
					preferences.load(in);
				}
			}
		} catch(IOException | IllegalArgumentException e) {
			// Ignore unavailable or malformed configuration preferences and use JVM defaults.
		}
		return preferences;
	}

	/**
	 * Applies a saved scale value before AWT initializes. Auto and invalid values preserve
	 * any explicit JVM property, while a positive finite number overrides it.
	 */
	private static void applyScalePreference(Properties prefs, String key) {
		String value = prefs.getProperty(key);
		if(value == null || value.isBlank() || "auto".equalsIgnoreCase(value.trim())) {
			return;
		}
		String scaleValue = value.trim();
		try {
			double scale = Double.parseDouble(scaleValue);
			if(Double.isFinite(scale) && scale > 0) {
				System.setProperty(key, scaleValue);
			}
		} catch(NumberFormatException | SecurityException e) {
			// Keep the JVM value; invalid preferences must never prevent Eclipse startup.
		}
	}

	/**
	 * Installs the named look and feel, resolving the class through this bundle's own class loader first.
	 * UIManager.setLookAndFeel(String) goes through the thread's context class loader, which under OSGi
	 * only finds a look and feel shipped inside the SWT fragment (see Bundle-ClassPath) if this bundle
	 * happens to be on the call stack. Names this loader cannot see, such as the JDK's platform look and
	 * feels, still go through the UIManager lookup.
	 */
	private static void installLookAndFeel(String lafName) throws Exception {
		Class<?> lafClass;
		try {
			lafClass = Class.forName(lafName, true, Utils.class.getClassLoader());
		} catch(ClassNotFoundException e) {
			javax.swing.UIManager.setLookAndFeel(lafName);
			return;
		}
		javax.swing.UIManager.setLookAndFeel((LookAndFeel)lafClass.getDeclaredConstructor().newInstance());
	}

	public static boolean isDarkTheme() {
		String darkProperty = System.getProperty(LOOK_AND_FEEL_DARK_THEME_PROPERTY);
		if(darkProperty != null) {
			return Boolean.parseBoolean(darkProperty);
		}
		java.awt.Color background = javax.swing.UIManager.getColor("Panel.background");
		if(background == null) {
			return javax.swing.UIManager.getLookAndFeel().getClass().getName().contains("Dark");
		}
		// Many dark look and feels, such as Dracula or Nord, do not have "Dark" in their name.
		return background.getRed() * 299 + background.getGreen() * 587 + background.getBlue() * 114 < 128000;
	}
	
	public static void installDefaultLookAndFeel() {
		try {
			applyLookAndFeel(getLookAndFeel());
		} catch(Exception e) {
			e.printStackTrace();
			try {
				applyLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
			} catch(Exception ignored) {}
		}
	}

	/** Applies a look and feel by class name. A null name selects the platform default. */
	public static void applyLookAndFeel(String lafName) throws Exception {
		capturePlatformSystemFont();
		String effectiveLafName = lafName == null || lafName.isBlank()
				? javax.swing.UIManager.getSystemLookAndFeelClassName() : lafName.trim();
		if(isFlatLaf(effectiveLafName)) {
			javax.swing.UIManager.put("defaultFont", LookAndFeelUtils.getSystemFont());
		}
		LookAndFeel lookAndFeel = javax.swing.UIManager.getLookAndFeel();
		if(lookAndFeel == null || !effectiveLafName.equals(lookAndFeel.getClass().getName())) {
			installLookAndFeel(effectiveLafName);
		}
		Boolean isLookAndFeelDecorated = isLookAndFeelDecorated();
		if(isLookAndFeelDecorated != null) {
			boolean isLafDecorated = isLookAndFeelDecorated.booleanValue();
			JFrame.setDefaultLookAndFeelDecorated(isLafDecorated);
			JDialog.setDefaultLookAndFeelDecorated(isLafDecorated);
		}
	}
	
	
	private static void capturePlatformSystemFont() {
		if(systemFontCaptured) {
			return;
		}
		systemFontCaptured = true;
		Font font = getLinuxDesktopFont();
		if (font != null) {
			LookAndFeelUtils.setSystemFont(font);
			return;
		}
		javax.swing.LookAndFeel activeLookAndFeel = javax.swing.UIManager.getLookAndFeel();
		try {
			String systemLookAndFeel = javax.swing.UIManager.getSystemLookAndFeelClassName();
			if(activeLookAndFeel == null || !activeLookAndFeel.getClass().getName().equals(systemLookAndFeel)) {
				javax.swing.UIManager.setLookAndFeel(systemLookAndFeel);
			}
			font = javax.swing.UIManager.getFont("Label.font");
		} catch(Exception e) {
			// Use LookAndFeelUtils' logical Dialog fallback when the platform font is unavailable.
		} finally {
			if(activeLookAndFeel != null && activeLookAndFeel != javax.swing.UIManager.getLookAndFeel()) {
				try {
					javax.swing.UIManager.setLookAndFeel(activeLookAndFeel);
				} catch(Exception e) {}
			}
		}
		LookAndFeelUtils.setSystemFont(font);
	}

	static Font getLinuxDesktopFont() {
		if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("linux")) {
			return null;
		}
		try {
			Process process = new ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", "font-name")
					.redirectErrorStream(true).start();
			if (!process.waitFor(500, TimeUnit.MILLISECONDS)) {
				process.destroyForcibly();
				return null;
			}
			if (process.exitValue() != 0) {
				return null;
			}
			String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			Font font = null;
			for (String line : output.split("\\R")) {
				Font candidate = parseDesktopFontDescription(line);
				if (candidate != null) {
					font = candidate;
				}
			}
			return font;
		} catch(IOException e) {
			return null;
		} catch(InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	static Font parseDesktopFontDescription(String description) {
		if (description == null) {
			return null;
		}
		String value = description.trim();
		if (value.length() >= 2 && ((value.charAt(0) == '\'' && value.charAt(value.length() - 1) == '\'')
				|| (value.charAt(0) == '"' && value.charAt(value.length() - 1) == '"'))) {
			value = value.substring(1, value.length() - 1).trim();
		} else if (value.startsWith("'") || value.endsWith("'") || value.startsWith("\"") || value.endsWith("\"")) {
			return null;
		}
		int sizeSeparator = value.lastIndexOf(' ');
		if (sizeSeparator < 1) {
			return null;
		}
		String fontName = value.substring(0, sizeSeparator).trim().replaceAll("\\s+", " ");
		float size;
		try {
			size = Float.parseFloat(value.substring(sizeSeparator + 1).trim());
		} catch(NumberFormatException e) {
			return null;
		}
		if (fontName.isEmpty() || !Float.isFinite(size) || size <= 0 || size > 512) {
			return null;
		}
		int style = Font.PLAIN;
		while (true) {
			int separator = fontName.lastIndexOf(' ');
			String styleName = (separator < 0 ? fontName : fontName.substring(separator + 1)).toLowerCase(Locale.ROOT);
			switch (styleName) {
			case "bold", "semibold", "demibold", "ultrabold", "heavy", "black" -> {
				style |= Font.BOLD;
				fontName = separator < 0 ? "" : fontName.substring(0, separator).trim();
			}
			case "italic", "oblique" -> {
				style |= Font.ITALIC;
				fontName = separator < 0 ? "" : fontName.substring(0, separator).trim();
			}
			case "regular", "normal", "medium", "book", "light", "thin" ->
				fontName = separator < 0 ? "" : fontName.substring(0, separator).trim();
			default -> {
				return new Font(fontName, style, Math.max(1, Math.round(size))).deriveFont(size);
			}
			}
			if (fontName.isEmpty()) {
				return null;
			}
		}
	}

	private static boolean isFlatLaf(String className) {
		try {
			ClassLoader loader = Utils.class.getClassLoader();
			Class<?> flatLaf = Class.forName("com.formdev.flatlaf.FlatLaf", false, loader);
			Class<?> selectedLookAndFeel = Class.forName(className, false, loader);
			return flatLaf.isAssignableFrom(selectedLookAndFeel);
		} catch(ClassNotFoundException | LinkageError e) {
			return false;
		}
	}

	protected static Boolean isLookAndFeelDecorated() {
		String value = System.getProperty(LOOK_AND_FEEL_DECORATED_PROPERTY);
		return value == null? null: new Boolean(value);
	}

	public static Boolean isUsingDefaultArrowButtons() {
		String value = System.getProperty(DEFAULT_ARROW_BUTTONS_PROPERTY);
		return value == null? null: new Boolean(value);
	}
	
	protected static Canvas panel = new Canvas();

	public static Component getDefaultComponent() {
		return panel;
	}

	static void installMouseListener(Component component, final Control control) {
		component.addMouseListener(new MouseListener() {
			public void mousePressed(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void mouseReleased(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void mouseClicked(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void mouseEntered(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void mouseExited(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
		});
		component.addMouseMotionListener(new MouseMotionListener() {
			public void mouseDragged(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void mouseMoved(MouseEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
		});
		component.addMouseWheelListener(new MouseWheelListener() {
			public void mouseWheelMoved(MouseWheelEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
		});
	}

	static void installKeyListener(Component component, final Control control) {
		component.setFocusTraversalKeysEnabled(false);
		component.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, Collections.emptySet());
		component.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, Collections.emptySet());
		component.addKeyListener(new KeyAdapter() {
			public void keyPressed(KeyEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void keyReleased(KeyEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void keyTyped(KeyEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
		});
	}

	static void installFocusListener(Component component, final Control control) {
		component.addFocusListener(new FocusListener() {
			public void focusGained(FocusEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void focusLost(FocusEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
		});
	}

	static void installComponentListener(Component component, final Control control) {
		component.addComponentListener(new ComponentListener() {
			public void componentHidden(ComponentEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void componentShown(ComponentEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void componentResized(ComponentEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
			public void componentMoved(ComponentEvent e) {
				if(control.isDisposed()) return;
				control.processEvent(e);
			}
		});
	}

	public static String escapeSwingXML(String s) {
		if(s == null) {
			return s;
		}
		int length = s.length();
		if(length == 0) {
			return s;
		}
		StringBuffer sb = new StringBuffer((int)(length * 1.1));
		for(int i=0; i < length; i++) {
			char c = s.charAt(i);
			switch(c) {
				case '<':
					sb.append("&lt;");
					break;
				case '>':
					sb.append("&gt;");
					break;
				case '&':
					sb.append("&amp;");
					break;
//				case '\'':
//					sb.append("&apos;");
//					break;
				case '\"':
					sb.append("&quot;");
					break;
				default:
					sb.append(c);
				break;
			}
		}
		return sb.toString();
	}

	public static String unescapeXML(String s) {
		if(s == null) {
			return s;
		}
		int length = s.length();
		if(length < 3) {
			return s;
		}
		char[] chars = new char[length];
		int pos = 0;
		for (int i = 0; i < length; i++) {
			char c = s.charAt(i);
			if(c == '&') {
				String right = s.substring(i + 1);
				if(right.startsWith("lt;")) {
					chars[pos] = '<';
					i += 3;
				} else if(right.startsWith("gt;")) {
					chars[pos] = '>';
					i += 3;
				} else if(right.startsWith("amp;")) {
					chars[pos] = '&';
					i += 4;
				} else if(right.startsWith("apos;")) {
					chars[pos] = '\'';
					i += 5;
				} else if(right.startsWith("quot;")) {
					chars[pos] = '\"';
					i += 5;
				} else {
					chars[pos++] = c;
				}
			} else {
				chars[pos++] = c;
			}
		}
		if(pos == chars.length) {
			return s;
		}
		return new String(chars, 0, pos);
	}

	public static String convertStringToHTML(String string) {
		if (string == null) {
			return null;
		}
		StringBuffer sb = new StringBuffer("<html>");
		for(int i=0; i<string.length(); i++) {
			char c = string.charAt(i);
			switch(c) {
			case '\r':
				sb.append("<p>");
				break;
			case '\n':
				sb.append("<p>");
				break;
			default:
				sb.append(Utils.escapeSwingXML(String.valueOf(c)));
				break;
			}
		}
		sb.append("</html>");
		return sb.toString();
	}

	public static int convertDnDActionsToSWT(int actions) {
		if(actions == 0) {
			return 0;
		}
		int swtActions = 0;
		if((actions & DnDConstants.ACTION_COPY) != 0) {
			swtActions |= DND.DROP_COPY;
		}
		if((actions & DnDConstants.ACTION_MOVE) != 0) {
			swtActions |= DND.DROP_MOVE;
		}
		if((actions & DnDConstants.ACTION_LINK) != 0) {
			swtActions |= DND.DROP_LINK;
		}
		return swtActions;
	}

	public static int convertDnDActionsToSwing(int actions) {
		if(actions == 0) {
			return 0;
		}
		int swingActions = 0;
		if((actions & DND.DROP_COPY) != 0) {
			swingActions |= DnDConstants.ACTION_COPY;
		}
		if((actions & DND.DROP_MOVE) != 0) {
			swingActions |= DnDConstants.ACTION_MOVE;
		}
		if((actions & DND.DROP_LINK) != 0) {
			swingActions |= DnDConstants.ACTION_LINK;
		}
		return swingActions;
	}
	
	static long timeStamp = System.currentTimeMillis();

	public static int getCurrentTime () {
		return (int)(System.currentTimeMillis() - timeStamp);
	}

	public static boolean isFlatLayout(Control control) {
		// Swing can process a queued repaint after the corresponding SWT widget is disposed.
		if(!(control instanceof Composite composite) || composite.isDisposed()) {
			return false;
		}
		Layout layout = composite.getLayout();
		if(layout == null) {
			return false;
		}
		if(layout instanceof FillLayout || layout instanceof RowLayout || layout instanceof StackLayout) {
			return true;
		}
		return false;
	}

	/**
	 * Get the line number for debuggin purposes.
	 * @return The line number of the caller, or a negative number if it could not be obtained.
	 */
	public static int getLineNumber() {
		StackTraceElement[] stackTraceElements = Thread.currentThread().getStackTrace();
		int i = 0;
		for(; i<stackTraceElements.length; i++) {
			StackTraceElement stackElement = stackTraceElements[i];
			if(stackElement.getClassName().equals("org.eclipse.swt.internal.swing.Utils") && stackElement.getMethodName().equals("getLineNumber")) {
				return stackTraceElements[i + 1].getLineNumber();
			}
		}
		return -1;
	}
	
	/**
	 * Indicates that the method is not implemented. It prints the corresponding frame from
	 * the stack trace to the standard error if the "swt.swing.debug" property is defined.
	 */
	public static void notImplemented() {
		if(System.getProperty("swt.swing.debug") == null) {
			return;
		}
		StackTraceElement[] stackTraceElements = Thread.currentThread().getStackTrace();
		int i = 0;
		for(; i<stackTraceElements.length; i++) {
			StackTraceElement stackElement = stackTraceElements[i];
			if(stackElement.getClassName().equals("org.eclipse.swt.internal.swing.Utils") && stackElement.getMethodName().equals("notImplemented")) {
				System.out.println("Not implemented: " + stackTraceElements[i + 1]);
				break;
			}
		}
		return;
	}

	public static void dumpTree(Component component) {
		Component topComponent = SwingUtilities.getWindowAncestor(component);
		dumpComponentTree(topComponent, 0, topComponent == component? null: component);
	}

	private static void dumpComponentTree(Component control, int depth, Component referenceControl) {
		StringBuffer sb = new StringBuffer();
		if(depth > 0) {
			int count = depth;
			if(control == referenceControl) {
				sb.append("> ");
				count--;
			}
			while(count-- > 0) {
				sb.append("  ");
			}
		}
		sb.append(control);
		System.out.println(sb.toString());
		if(control instanceof Container) {
			Component[] children = ((Container)control).getComponents();
			for(int i=0; i<children.length; i++) {
				dumpComponentTree(children[i], depth + 1, referenceControl);
			}
		}
	}
	
	public static void dumpTree(Control control) {
		Shell shell = control.getShell();
		dumpControlTree(shell, 0, shell == control? null: control);
	}

	private static void dumpControlTree(Control control, int depth, Control referenceControl) {
		StringBuffer sb = new StringBuffer();
		if(depth > 0) {
			int count = depth;
			if(control == referenceControl) {
				sb.append("> ");
				count--;
			}
			while(count-- > 0) {
				sb.append("  ");
			}
		}
		sb.append(control);
		Rectangle bounds = control.getBounds();
		sb.append(" - [").append(bounds.x).append(", ").append(bounds.y).append(", ").append(bounds.width).append(", ").append(bounds.height).append(']');
		if(control instanceof Composite) {
			Layout layout = ((Composite)control).getLayout();
			if(layout != null) {
				sb.append(" - ").append(layout.getClass().getName());
			}
		}
		System.out.println(sb.toString());
		if(control instanceof Composite) {
			Control[] children = ((Composite)control).getChildren();
			for(int i=0; i<children.length; i++) {
				dumpControlTree(children[i], depth + 1, referenceControl);
			}
		}
	}
	
	public static void paintComponentImmediately(Component component) {
		if(SwingUtilities.isEventDispatchThread()) {
			synchronized(component.getTreeLock()) {
				RepaintManager repaintManager = RepaintManager.currentManager(component);
				repaintManager.validateInvalidComponents();
				repaintManager.paintDirtyRegions();
			}
			return;
		}
		synchronized(component.getTreeLock()) {
			component.paint(component.getGraphics());
		}
	}

//	public static String getSWTSwingUIThreadsNamePrefix() {
//		return "SWTSwing UI - ";
//	}

	public static void paintTiledImage(Component component, Graphics g, ImageIcon backgroundImageIcon) {
		Dimension size = component.getSize();
		paintTiledImage(g, backgroundImageIcon, 0, 0, size.width, size.height);
	}
	
	public static void paintTiledImage(Graphics g, ImageIcon backgroundImageIcon, int x, int y, int width, int height) {
		if(backgroundImageIcon == null) {
			return;
		}
		int iconWidth = backgroundImageIcon.getIconWidth();
		int iconHeight = backgroundImageIcon.getIconHeight();
		if(iconWidth <= 0 || iconHeight <= 0) {
			return;
		}
		int xCount = width / iconWidth + (width % iconWidth == 0? 0: 1);
		int yCount = height / iconHeight + (height % iconHeight == 0? 0: 1);
		Image image = backgroundImageIcon.getImage();
		for(int i=0; i<xCount; i++) {
			for(int j=0; j<yCount; j++) {
				g.drawImage(image, i * iconWidth + x, j * iconHeight + y, null);
			}
		}
	}
	
	private static Map<?, ?> desktopHints = null;
	
	public static void addDesktopRenderingHints(Graphics2D g) {
		if (desktopHints == null) { 
			Toolkit tk = Toolkit.getDefaultToolkit(); 
			desktopHints = (Map<?, ?>) (tk.getDesktopProperty("awt.font.desktophints")); 
		}
		if (desktopHints != null) { 
			g.addRenderingHints(desktopHints); 
		}
	}
	
	public static void throwUncheckedException(Throwable e) {
		if(e == null) {
			return;
		}
		if(e instanceof Error) {
			throw (Error)e;
		} else if(e instanceof RuntimeException) {
			throw (RuntimeException)e;
		} else {
			e.printStackTrace();
		}
	}
	
	public static int previousModifiersEx;
	public static int modifiersEx;

	public static void storeModifiersEx(int modifiersEx) {
		Utils.previousModifiersEx = Utils.modifiersEx;
		Utils.modifiersEx = modifiersEx;
	}
	
	public static boolean isLocalDragAndDropInProgress;
	
	public static Control capturedControl;
	
	public static boolean redispatchEvent(Control control, AWTEvent e) {
		if(e instanceof MouseEvent && capturedControl != null && capturedControl != control) {
			Component target = ((CControl)capturedControl.handle).getClientArea();
			MouseEvent me = (MouseEvent)e;
			java.awt.Point point = SwingUtilities.convertPoint((Component)me.getSource(), me.getX(), me.getY(), target);
			if(me.getID() == MouseEvent.MOUSE_WHEEL) {
				MouseWheelEvent mwe = (MouseWheelEvent)me;
				me = new MouseWheelEvent(target, mwe.getID(), mwe.getWhen(), mwe.getModifiers(), point.x, point.y, mwe.getClickCount(), mwe.isPopupTrigger(), mwe.getScrollType(), mwe.getScrollAmount(), mwe.getWheelRotation());
			} else {
				me = new MouseEvent(target, me.getID(), me.getWhen(), me.getModifiers(), point.x, point.y, me.getClickCount(), me.isPopupTrigger());
			}
			target.dispatchEvent(me);
			return true;
		}
		return false;
	}
	
	public static Cursor globalCursor;
	
	public static void setGlobalCursor(Cursor globalCursor) {
		Utils.globalCursor = globalCursor;
	}
	
}
