package org.eclipse.swt.graphics;

import org.eclipse.swt.SWT;

/**
 * Callback used by SWT to draw an image for a requested size or zoom level.
 */
public interface ImageGcDrawer {
	void drawOn (GC gc, int imageWidth, int imageHeight);
	default void postProcess (ImageData imageData) {}
	default int getGcStyle () { return SWT.NONE; }
}
