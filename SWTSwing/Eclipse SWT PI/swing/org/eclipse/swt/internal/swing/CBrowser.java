/*
 * Christopher Deckers (chrriis@nextencia.net)
 * http://www.nextencia.net
 * 
 * See the file "readme.txt" for information on usage and redistribution of
 * this file, and for a DISCLAIMER OF ALL WARRANTIES.
 */
package org.eclipse.swt.internal.swing;

import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;

import javax.swing.JEditorPane;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.Document;
import javax.swing.text.Style;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

import org.eclipse.swt.SWT;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.widgets.Control;

class CBrowserImplementation extends JScrollPane implements CBrowser {
	
	protected Browser handle;
	protected JEditorPane editorPane;
	
	public Container getSwingComponent() {
		return editorPane;
	}
	
	public Control getSWTHandle() {
		return handle;
	}
	
	protected UserAttributeHandler userAttributeHandler;
	
	public UserAttributeHandler getUserAttributeHandler() {
		return userAttributeHandler;
	}
	
	public CBrowserImplementation(Browser browser, int style) {
		this.handle = browser;
		editorPane = new JEditorPane() {
			public Color getBackground() {
				return CBrowserImplementation.this != null && userAttributeHandler != null && userAttributeHandler.background != null? userAttributeHandler.background: super.getBackground();
			}
			public Color getForeground() {
				return CBrowserImplementation.this != null && userAttributeHandler != null && userAttributeHandler.foreground != null? userAttributeHandler.foreground: super.getForeground();
			}
			public Font getFont() {
				return CBrowserImplementation.this != null && userAttributeHandler != null && userAttributeHandler.font != null? userAttributeHandler.font: super.getFont();
			}
			public Cursor getCursor() {
				if(Utils.globalCursor != null) {
					return Utils.globalCursor;
				}
				return CBrowserImplementation.this != null && userAttributeHandler != null && userAttributeHandler.cursor != null? userAttributeHandler.cursor: super.getCursor();
			}
			@Override
			protected InputStream getStream(URL page) throws IOException {
				return super.getStream(resolveRedirects(page));
			}
		};
		userAttributeHandler = new UserAttributeHandler(editorPane);
		// Load pages synchronously: the asynchronous PageLoader (SwingWorker) never installs
		// the loaded document in SWTSwing, which leaves the browser empty.
		// The kit is also registered for text/html, otherwise setPage() swaps in the default
		// (asynchronous) HTMLEditorKit when it applies the content type of the HTTP response.
		HTMLEditorKit synchronousHtmlKit = new HTMLEditorKit() {
			@Override
			public Document createDefaultDocument() {
				Document document = super.createDefaultDocument();
				if(document instanceof AbstractDocument) {
					((AbstractDocument)document).setAsynchronousLoadPriority(-1);
				}
				return document;
			}
		};
		editorPane.setEditorKitForContentType("text/html", synchronousHtmlKit);
		editorPane.setEditorKit(synchronousHtmlKit);
		JViewport viewport = getViewport();
		viewport.setView(editorPane);
		init(style);
	}
	
	private static final int MAX_REDIRECTS = 5;
	
	/**
	 * Follows HTTP redirects up front. JEditorPane follows them itself, but takes the Location
	 * literally, so an https page redirecting to http (e.g. eclipse.org adding a trailing slash)
	 * ends in a 403. A redirect from https to http on the same host is kept on https.
	 */
	private static URL resolveRedirects(URL page) throws IOException {
		URL current = page;
		for(int i = 0; i < MAX_REDIRECTS; i++) {
			if(!(current.openConnection() instanceof HttpURLConnection connection)) {
				return current;
			}
			connection.setInstanceFollowRedirects(false);
			connection.setRequestMethod("HEAD");
			int code = connection.getResponseCode();
			String location = connection.getHeaderField("Location");
			connection.disconnect();
			if(code < 300 || code >= 400 || location == null) {
				return current;
			}
			try {
				URI next = current.toURI().resolve(location);
				if("https".equalsIgnoreCase(current.getProtocol()) && "http".equalsIgnoreCase(next.getScheme()) && current.getHost().equalsIgnoreCase(next.getHost())) {
					next = new URI("https", next.getUserInfo(), next.getHost(), next.getPort() == 80? -1: next.getPort(), null, null, null)
							.resolve(next.getRawPath() + (next.getRawQuery() == null? "": "?" + next.getRawQuery()));
				}
				current = next.toURL();
			} catch(URISyntaxException | IllegalArgumentException e) {
				return current;
			}
		}
		return current;
	}
	
	protected void init(int style) {
		editorPane.setEditable(false);
		editorPane.putClientProperty(JEditorPane.W3C_LENGTH_UNITS, Boolean.TRUE);
		editorPane.addHyperlinkListener(new HyperlinkListener() {
			public void hyperlinkUpdate(HyperlinkEvent e) {
				if(e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
					URL url = e.getURL();
					// Custom schemes (e.g. eclipse+command:) have no URL handler, so getURL() is null.
					String urlString = url != null? url.toExternalForm(): e.getDescription();
					if(urlString == null) {
						return;
					}
					BrowserLocationChangingEvent browserLocationChangingEvent = new BrowserLocationChangingEvent(CBrowserImplementation.this, urlString);
					handle.processEvent(browserLocationChangingEvent);
					if(!browserLocationChangingEvent.isConsumed() && url != null) {
						try {
							forwardActionList.clear();
							backActionList.add(getCurrentCommand());
							editorPane.setPage(url);
							handle.processEvent(new BrowserLocationChangedEvent(CBrowserImplementation.this, urlString));
						} catch(Exception ex) {
							ex.printStackTrace();
						}
					}
				}
			}
		});
		if((style & SWT.BORDER) == 0) {
			setBorder(null);
			editorPane.setBorder(null);
		}
	}
	
	public Container getClientArea() {
		return this;
	}
	
	public void setBackgroundImage(Image backgroundImage) {
		// TODO: implement
	}
	
	public void setBackgroundInheritance(int backgroundInheritanceType) {
//			switch(backgroundInheritanceType) {
//			case NO_BACKGROUND_INHERITANCE: setOpaque(true); break;
//			case PREFERRED_BACKGROUND_INHERITANCE:
//			case BACKGROUND_INHERITANCE: setOpaque(false); break;
//			}
	}
	
	public void stop() {
		
	}
	
	protected Runnable getCurrentCommand() {
		final String text = editorPane.getText();
		return new Runnable() {
			public void run() {
				editorPane.setText(text);
			}
		};
	}
	
//		protected boolean isRunningAction;
	protected ArrayList<Runnable> backActionList = new ArrayList<>();
	protected ArrayList<Runnable> forwardActionList = new ArrayList<>();
	
	public boolean back() {
		if(!isBackEnabled()) {
			return false;
		}
//			isRunningAction = true;
		forwardActionList.add(getCurrentCommand());
		backActionList.remove(backActionList.size() - 1).run();
//			isRunningAction = false;
		return true;
	}
	
	public boolean forward() {
		if(!isForwardEnabled()) {
			return false;
		}
//			isRunningAction = true;
		backActionList.add(getCurrentCommand());
		forwardActionList.remove(forwardActionList.size() - 1).run();
//			isRunningAction = false;
		return true;
	}
	
	public String getText() {
		URL url = editorPane.getPage();
		return url == null? "": url.toString();
	}
	  
	public String getURL() {
		URL url = editorPane.getPage();
		return url == null? "": url.toString();
	}
	
	public boolean setURL(String url, String postData, String[] headers) {
		if(url != null && url.startsWith("file://")) {
			url = "file:/" + url.substring("file://".length());
		}
		BrowserLocationChangingEvent browserLocationChangingEvent = new BrowserLocationChangingEvent(CBrowserImplementation.this, url);
		handle.processEvent(browserLocationChangingEvent);
		if(!browserLocationChangingEvent.isConsumed()) {
			try {
				forwardActionList.clear();
				backActionList.add(getCurrentCommand());
				editorPane.setPage(url);
				handle.processEvent(new BrowserLocationChangedEvent(CBrowserImplementation.this, url));
				return true;
			} catch(Exception ex) {
				ex.printStackTrace();
			}
		}
		return false;
//		try {
//			forwardActionList.clear();
//			backActionList.add(getCurrentCommand());
//			editorPane.setPage(url);
//			return true;
//		} catch(Exception e) {
//			return false;
//		}
	}
	
	public void refresh() {
		Runnable runnable = getCurrentCommand();
		editorPane.setText("");
		runnable.run();
	}
	
	public boolean isBackEnabled() {
		return !backActionList.isEmpty();
	}
	
	public boolean isForwardEnabled() {
		return !forwardActionList.isEmpty();
	}
	
	public boolean setText(String html, boolean trusted) {
		try {
			forwardActionList.clear();
			backActionList.add(getCurrentCommand());
			editorPane.setText(html);
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					editorPane.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
				}
			});
			return true;
		} catch(Exception e) {
			// TODO: test that an exception is thrown if the editor kit cannot handle the text.
			return false;
		}
	}
	
	protected void adjustStyles() {
		StyleSheet styles = ((HTMLDocument)editorPane.getDocument()).getStyleSheet();
		int screenResolution = Toolkit.getDefaultToolkit().getScreenResolution();
		for(Enumeration<?> rules = styles.getStyleNames(); rules.hasMoreElements(); ) {
			String rName = (String) rules.nextElement();
			adjustStyle(styles, styles.getStyle(rName), screenResolution);
		}
	}
	
	protected static void adjustStyle(StyleSheet styles, Style rule, int screenResolution) {
		for(Enumeration<?> e=rule.getAttributeNames(); e.hasMoreElements(); ) {
			Object name = e.nextElement();
			Object value = rule.getAttribute(name);
			if(value instanceof Style) {
				adjustStyle(styles, (Style)value, screenResolution);
			} else if(name instanceof javax.swing.text.html.CSS.Attribute) {
				String s = value.toString();
				if(s.endsWith("pt") || s.endsWith("px") || s.endsWith("mm") || s.endsWith("cm") || s.endsWith("pc") || s.endsWith("in")) {
					try {
						double d = new Double(s.substring(0, s.length() - 2)).doubleValue() * screenResolution / 72d;
						styles.addCSSAttribute(rule, (javax.swing.text.html.CSS.Attribute)name, d + s.substring(s.length() - 2));
					} catch(Exception ex) {}
				}
			}
		}
	}

}

public interface CBrowser extends CComposite {


	public static class Factory {
		private Factory() {}

		public static CBrowser newInstance(Browser browser, int style) {
//			if ((style & SWT.SIMPLE) != 0) {
			return new CBrowserImplementation(browser, style);
		}

	}

	public void stop();
	
	public boolean back();

	public boolean forward();

	public String getText();
	
	public String getURL();
	
	public boolean setURL(String url, String postData, String[] headers);
	
	public void refresh();

	public boolean isBackEnabled();

	public boolean isForwardEnabled();

	public boolean setText(String html, boolean trusted);

}
