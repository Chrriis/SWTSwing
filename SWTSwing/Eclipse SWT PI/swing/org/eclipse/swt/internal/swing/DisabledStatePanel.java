/*
 * Christopher Deckers (chrriis@nextencia.net)
 * http://www.nextencia.net
 * 
 * See the file "readme.txt" for information on usage and redistribution of
 * this file, and for a DISCLAIMER OF ALL WARRANTIES.
 */
package org.eclipse.swt.internal.swing;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

public class DisabledStatePanel extends JPanel {

	protected Control control;

	/**
	 * Set by {@link #release()}, so that a reattachment scheduled before the release does nothing afterwards.
	 */
	protected boolean isReleased;

	protected HierarchyListener hierarchyListener = new HierarchyListener() {
		public void hierarchyChanged(HierarchyEvent e) {
			if((e.getChangeFlags() & HierarchyEvent.HIERARCHY_CHANGED) != 0) {
				// AWT delivers hierarchy events from inside its loop over a container's children. Changing the
				// component tree right here shrinks the list it is walking and ends in an
				// IndexOutOfBoundsException, which aborted e4's restore of a zoomed part stack at startup.
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						reattach();
					}
				});
			}
		}
	};

	/**
	 * Keeps this overlay directly above the control after the control moved: in the control's current parent,
	 * one step above it in the z-order, or removed when the control has no parent any more.
	 * <p>
	 * This used to re-add the control itself instead of the overlay, which sent the control to the bottom of
	 * its parent's z-order and undid any moveAbove that had just put it on top.
	 * </p>
	 */
	protected void reattach() {
		if(isReleased || control.isDisposed()) {
			return;
		}
		Component component = control.handle;
		Container newParent = component.getParent();
		Container oldParent = getParent();
		if(newParent == null) {
			if(oldParent != null) {
				oldParent.remove(this);
				refresh(oldParent);
			}
			return;
		}
		boolean isRootPane = newParent instanceof RootPaneContainer;
		Container target = isRootPane ? ((RootPaneContainer)newParent).getContentPane() : newParent;
		if(target == oldParent) {
			int expectedIndex = isRootPane ? 0 : target.getComponentZOrder(component) - 1;
			if(target.getComponentZOrder(this) == expectedIndex) {
				return;
			}
		}
		if(oldParent != null) {
			oldParent.remove(this);
			if(oldParent != target) {
				refresh(oldParent);
			}
		}
		// Lower index means further on top, so inserting at the control's index puts the overlay right above it.
		target.add(this, isRootPane ? 0 : target.getComponentZOrder(component));
		adjustBounds();
		checkFocus();
		refresh(target);
	}

	private static void refresh(Container container) {
		if(container instanceof JComponent) {
			((JComponent)container).revalidate();
			container.repaint();
		} else {
			container.invalidate();
			container.validate();
			container.repaint();
		}
	}

	protected ComponentListener componentListener = new ComponentAdapter() {
		public void componentResized(ComponentEvent e) {
			adjustBounds();
		}
		public void componentMoved(ComponentEvent e) {
			adjustBounds();
		}
	};

	public DisabledStatePanel(Control control) {
		super(null);
		this.control = control;
		enableEvents(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
		setOpaque(false);
		adjustBounds();
		Component component = control.handle;
		Container parent = component.getParent();
		if(parent != null) {
			if(parent instanceof RootPaneContainer) {
				((RootPaneContainer)parent).getContentPane().add(this, 0);
			} else {
				parent.add(this, 0);
			}
			revalidate();
			checkFocus();
		}
		component.addHierarchyListener(hierarchyListener);
		component.addComponentListener(componentListener);
	}

	protected void checkFocus() {
		Component component = control.handle;
		Container parent = component.getParent();
		if(component.isFocusOwner()) {
			parent.transferFocus();
		} else if(component instanceof Container) {
			Window window = SwingUtilities.getWindowAncestor(parent);
			if(window != null) {
				Component focusOwner = window.getFocusOwner();
				if(focusOwner != null && ((Container)component).isAncestorOf(focusOwner)) {
					parent.transferFocus();
				}
			}
		}
	}

	protected void processEvent(AWTEvent e) {
		if(control.isDisposed()) {
			return;
		}
		Composite parent = control.getParent();
		if(e instanceof MouseEvent) {
			MouseEvent me = (MouseEvent)e;
			Point point = SwingUtilities.convertPoint(control.handle, me.getPoint(), parent.handle);
			if(e instanceof MouseWheelEvent) {
				MouseWheelEvent mwe = (MouseWheelEvent)e;
				parent.processEvent(new MouseWheelEvent(parent.handle, mwe.getID(), mwe.getWhen(), mwe.getModifiersEx(), point.x, point.y, mwe.getClickCount(), mwe.isPopupTrigger(), mwe.getScrollType(), mwe.getScrollAmount(), mwe.getWheelRotation()));
			} else {
				parent.processEvent(new MouseEvent(parent.handle, me.getID(), me.getWhen(), me.getModifiersEx(), point.x, point.y, me.getClickCount(), me.isPopupTrigger(), me.getButton()));
			}
		} else if(e instanceof KeyEvent) {
			KeyEvent ke = (KeyEvent)e;
			parent.processEvent(new KeyEvent(parent.handle, ke.getID(), ke.getWhen(), ke.getModifiersEx(), ke.getKeyCode(), ke.getKeyChar(), ke.getKeyLocation()));
		}
	}

	protected void adjustBounds() {
		if(control != null && control.handle != null) {
			setBounds(control.handle.getBounds());
		}
	}

	public void release() {
		isReleased = true;
		Component component = control.handle;
		Container parent = component.getParent();
		if(parent != null) {
			parent.remove(this);
			revalidate();
		}
		component.removeHierarchyListener(hierarchyListener);
		component.removeComponentListener(componentListener);
	}

}
