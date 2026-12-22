package org.eclipse.swt.swing.preferences;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import org.eclipse.core.runtime.Platform;
import org.eclipse.jdt.ui.PreferenceConstants;
import org.eclipse.jdt.ui.text.IJavaColorConstants;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferenceConverter;
import org.eclipse.jface.util.IPropertyChangeListener;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.ui.editors.text.EditorsUI;
import org.eclipse.ui.texteditor.AbstractTextEditor;

/** Applies scheme colors as a reversible runtime overlay on editor preferences. */
public final class EditorColorOverlay {

	private record Snapshot(String defaultValue, boolean wasDefault, String value) {
	}

	private final Map<IPreferenceStore, Map<String, Snapshot>> snapshots = new IdentityHashMap<>();
	private final Map<IPreferenceStore, IPropertyChangeListener> listeners = new IdentityHashMap<>();
	private boolean applying;
	private boolean restoring;
	private final IPreferenceStore editorStore;
	private final IPreferenceStore javaStore;
	private boolean applied;

	public EditorColorOverlay() {
		this(EditorsUI.getPreferenceStore(), PreferenceConstants.getPreferenceStore());
	}

	EditorColorOverlay(IPreferenceStore editorStore, IPreferenceStore javaStore) {
		this.editorStore = editorStore;
		this.javaStore = javaStore;
	}

	/** Returns the store that editors listen to for the given bundle, or null if there is none. Both bundles are optional. */
	static IPreferenceStore getStore(String bundleName) {
		if (Platform.getBundle(bundleName) == null) {
			return null;
		}
		return switch (bundleName) {
		case "org.eclipse.ui.editors" -> EditorsUI.getPreferenceStore();
		case "org.eclipse.jdt.ui" -> PreferenceConstants.getPreferenceStore();
		default -> null;
		};
	}

	public void apply(EditorScheme scheme) {
		if (applied || scheme == null) {
			return;
		}
		applied = true;
		try {
			applyEditorColors(editorStore, scheme);
			applyJavaColors(javaStore, scheme);
			registerListeners();
		} catch (RuntimeException | LinkageError e) {
			restore();
			throw e;
		}
	}

	/** Restores both the preference defaults and the user's explicit values. */
	public void restore() {
		if (restoring || !applied) {
			return;
		}
		restoring = true;
		try {
			listeners.forEach(IPreferenceStore::removePropertyChangeListener);
			listeners.clear();
			for (Map.Entry<IPreferenceStore, Map<String, Snapshot>> storeEntry : snapshots.entrySet()) {
				IPreferenceStore store = storeEntry.getKey();
				for (Map.Entry<String, Snapshot> entry : storeEntry.getValue().entrySet()) {
					String key = entry.getKey();
					Snapshot snapshot = entry.getValue();
					store.setDefault(key, snapshot.defaultValue());
					if (snapshot.wasDefault()) {
						store.setToDefault(key);
					} else {
						store.setValue(key, snapshot.value());
					}
				}
			}
			snapshots.clear();
		} finally {
			restoring = false;
			applied = false;
		}
	}

	private void applyEditorColors(IPreferenceStore store, EditorScheme scheme) {
		applyColor(store, AbstractTextEditor.PREFERENCE_COLOR_BACKGROUND, scheme.getBackground());
		applyColor(store, AbstractTextEditor.PREFERENCE_COLOR_FOREGROUND, scheme.getForeground());
		applyColor(store, AbstractTextEditor.PREFERENCE_COLOR_SELECTION_BACKGROUND, scheme.getSelectionBackground());
		applyColor(store, AbstractTextEditor.PREFERENCE_COLOR_SELECTION_FOREGROUND, scheme.getSelectionForeground());
		if (scheme.getBackground() != null) {
			applyValue(store, AbstractTextEditor.PREFERENCE_COLOR_BACKGROUND_SYSTEM_DEFAULT, "false");
		}
		if (scheme.getForeground() != null) {
			applyValue(store, AbstractTextEditor.PREFERENCE_COLOR_FOREGROUND_SYSTEM_DEFAULT, "false");
		}
		if (scheme.getSelectionBackground() != null) {
			applyValue(store, AbstractTextEditor.PREFERENCE_COLOR_SELECTION_BACKGROUND_SYSTEM_DEFAULT, "false");
		}
		if (scheme.getSelectionForeground() != null) {
			applyValue(store, AbstractTextEditor.PREFERENCE_COLOR_SELECTION_FOREGROUND_SYSTEM_DEFAULT, "false");
		}
		// Some Eclipse products expose a separate caret key; the standard editor API does not.
		applyColor(store, "AbstractTextEditor.Color.Caret", scheme.getCaretColor());
	}

	private void applyJavaColors(IPreferenceStore store, EditorScheme scheme) {
		applyAttribute(store, IJavaColorConstants.JAVA_DEFAULT, scheme, "DEFAULT_IDENTIFIER", "DEFAULT_ATTRIBUTE");
		applyAttribute(store, IJavaColorConstants.JAVA_MULTI_LINE_COMMENT, scheme, "DEFAULT_BLOCK_COMMENT");
		applyAttribute(store, IJavaColorConstants.JAVA_SINGLE_LINE_COMMENT, scheme, "DEFAULT_LINE_COMMENT");
		applyAttribute(store, IJavaColorConstants.JAVA_KEYWORD, scheme, "DEFAULT_KEYWORD", "JAVA_KEYWORD");
		applyAttribute(store, IJavaColorConstants.JAVA_KEYWORD_RETURN, scheme, "DEFAULT_KEYWORD", "JAVA_KEYWORD");
		applyAttribute(store, IJavaColorConstants.JAVA_STRING, scheme, "DEFAULT_STRING", "JAVA_STRING");
		applyAttribute(store, IJavaColorConstants.JAVA_METHOD_NAME, scheme, "DEFAULT_FUNCTION_DECLARATION",
				"DEFAULT_FUNCTION_CALL", "DEFAULT_STATIC_METHOD");
		applyAttribute(store, IJavaColorConstants.JAVA_OPERATOR, scheme, "DEFAULT_OPERATION_SIGN");
		applyAttribute(store, IJavaColorConstants.JAVA_BRACKET, scheme, "DEFAULT_BRACES", "DEFAULT_BRACKETS");
		applyAttribute(store, IJavaColorConstants.JAVA_TYPE, scheme, "DEFAULT_CLASS_REFERENCE", "DEFAULT_CLASS_NAME",
				"Class");
		applyAttribute(store, IJavaColorConstants.JAVA_ANNOTATION, scheme, "Annotation", "ANNOTATION_NAME_ATTRIBUTES",
				"ANNOTATION_ATTRIBUTE_NAME_ATTRIBUTES");
		applyAttribute(store, IJavaColorConstants.TASK_TAG, scheme, "TODO_DEFAULT_ATTRIBUTES", "DEFAULT_TODO");
		applyAttribute(store, IJavaColorConstants.JAVADOC_KEYWORD, scheme, "DEFAULT_DOC_COMMENT_TAG_VALUE",
				"DOC_COMMENT_TAG_VALUE", "DEFAULT_DOC_COMMENT_TAG");
		applyAttribute(store, IJavaColorConstants.JAVADOC_TAG, scheme, "DEFAULT_DOC_COMMENT_TAG", "JAVA_DOC_TAG");
		applyAttribute(store, IJavaColorConstants.JAVADOC_LINK, scheme, "DOC_COMMENT_LINK", "JAVA_DOC_MARKUP");
		applyAttribute(store, IJavaColorConstants.JAVADOC_DEFAULT, scheme, "DEFAULT_DOC_COMMENT", "JAVA_DOC_COMMENT");
	}

	private void applyAttribute(IPreferenceStore store, String key, EditorScheme scheme, String... names) {
		applyColor(store, key, scheme.getAttributeForeground(names));
	}

	private void applyColor(IPreferenceStore store, String key, RGB color) {
		if (color == null) {
			return;
		}
		applyValue(store, key, color.red + "," + color.green + "," + color.blue);
	}

	private void applyValue(IPreferenceStore store, String key, String value) {
		if (!store.contains(key)) {
			return;
		}
		String defaultValue = store.getDefaultString(key);
		if (defaultValue == null || defaultValue.isEmpty()) {
			return;
		}
		Map<String, Snapshot> storeSnapshots = snapshots.computeIfAbsent(store, ignored -> new HashMap<>());
		Snapshot snapshot = storeSnapshots.computeIfAbsent(key,
				ignored -> new Snapshot(defaultValue, store.isDefault(key), store.getString(key)));
		String oldValue = store.getString(key);
		applying = true;
		try {
			store.setDefault(key, value);
			if (snapshot.wasDefault()) {
				// Changed defaults are not announced; editors that are already open need the event.
				if (!oldValue.equals(value)) {
					store.firePropertyChangeEvent(key, oldValue, value);
				}
			} else {
				store.setValue(key, value);
			}
		} finally {
			applying = false;
		}
	}

	private void registerListeners() {
		for (IPreferenceStore store : snapshots.keySet()) {
			IPropertyChangeListener listener = event -> {
				if (applying || restoring) {
					return;
				}
				Map<String, Snapshot> storeSnapshots = snapshots.get(store);
				Snapshot previous = storeSnapshots == null ? null : storeSnapshots.get(event.getProperty());
				if (previous != null) {
					storeSnapshots.put(event.getProperty(), new Snapshot(previous.defaultValue(),
							store.isDefault(event.getProperty()), store.getString(event.getProperty())));
				}
			};
			listeners.put(store, listener);
			store.addPropertyChangeListener(listener);
		}
	}
}
