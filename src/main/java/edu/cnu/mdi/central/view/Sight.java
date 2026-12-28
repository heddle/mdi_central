package edu.cnu.mdi.central.view;

import java.awt.Rectangle;
import java.awt.geom.Area;

import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;

/** Tells whether any of a view can be seen. */
final class Sight {

    private Sight() {
    }

    static boolean of(JInternalFrame view) {
        if (!view.isShowing() || view.isIcon()) {
            return false;
        }
        if (!(view.getParent() instanceof JDesktopPane desktop)) {
            return true;
        }
        Area left = new Area(view.getBounds().intersection(new Rectangle(desktop.getSize())));
        for (JInternalFrame other : desktop.getAllFrames()) {
            if (other != view && other.isShowing() && !other.isIcon() && above(desktop, other, view)) {
                left.subtract(new Area(other.getBounds()));
            }
        }
        return !left.isEmpty();
    }

    private static boolean above(JDesktopPane desktop, JInternalFrame one, JInternalFrame other) {
        return desktop.getComponentZOrder(one) < desktop.getComponentZOrder(other);
    }
}
