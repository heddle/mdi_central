package edu.cnu.mdi.central.view;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

import javax.swing.SwingUtilities;

import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Units;

/** The potential and the effective potential, with the levels of one angular momentum. The energy can be dragged. */
final class EnergyPlot extends WavePlot {

    private static final long serialVersionUID = 1L;
    private static final int REACH = 5;

    private final transient Workbench bench;
    private boolean holding;

    EnergyPlot(Workbench bench) {
        super("", "Energy");
        this.bench = bench;
        setDecorations(this::drawBehind, this::drawFront);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(onEnergy(e) ? Cursor.N_RESIZE_CURSOR
                        : levelAt(e) != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e) || e.isPopupTrigger()) {
                    return;
                }
                if (onEnergy(e)) {
                    holding = true;
                    bench.beginDrag();
                } else if (levelAt(e) != null) {
                    bench.select(levelAt(e));
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (holding) {
                    bench.tryEnergy(dataY(e.getY()));
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (holding) {
                    holding = false;
                    bench.endDrag("Change Energy");
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private boolean inside(MouseEvent e) {
        Rectangle frame = getActiveBounds();
        return frame != null && frame.contains(e.getPoint());
    }

    private boolean onEnergy(MouseEvent e) {
        return inside(e) && Math.abs(screenY(bench.energy()) - e.getY()) <= REACH;
    }

    private Level levelAt(MouseEvent e) {
        Level nearest = null;
        double best = REACH + 0.5;
        if (inside(e)) {
            for (Level v : bench.levels(bench.l())) {
                double away = Math.abs(screenY(v.energy()) - e.getY());
                if (away < best) {
                    best = away;
                    nearest = v;
                }
            }
        }
        return nearest;
    }

    private void drawBehind(Graphics2D g2) {
        Rectangle frame = getActiveBounds();
        if (!traces().isEmpty()) {
            // The effective potential comes last.
            Trace line = traces().get(traces().size() - 1);
            Path2D path = new Path2D.Double();
            double bottom = frame.y + frame.height + 10.0;
            path.moveTo(screenX(line.x()[0]), bottom);
            for (int i = 0; i < line.x().length; i++) {
                path.lineTo(screenX(line.x()[i]), Math.max(frame.y - 10.0, Math.min(bottom, screenY(line.y()[i]))));
            }
            path.lineTo(screenX(line.x()[line.x().length - 1]), bottom);
            path.closePath();
            g2.setColor(new Color(0xe2e8f0));
            g2.fill(path);
        }
        double wall = bench.potential().wall();
        if (wall < getWorld().getMaxX()) {
            g2.setColor(new Color(0xa0aec0));
            g2.fill(new java.awt.geom.Rectangle2D.Double(screenX(wall), frame.y, frame.width, frame.height));
        }
        FontMetrics fm = g2.getFontMetrics();
        for (Level v : bench.levels(bench.l())) {
            if (v == bench.level()) {
                continue;
            }
            horizontal(g2, v.energy(), new Color(0xa0aec0), 1, false);
            double y = screenY(v.energy());
            // The name goes above the line, so there must be no other line there.
            double room = y - screenY(bench.energy());
            boolean clear = Math.abs(room) >= fm.getHeight() - 2 && bench.levels(bench.l()).stream()
                    .noneMatch(other -> other.energy() > v.energy() && y - screenY(other.energy()) < fm.getAscent());
            if (clear) {
                g2.setColor(GRAY);
                right(g2, v.name(bench.potential().units()), (float) y - 2);
            }
        }
    }

    private void drawFront(Graphics2D g2) {
        Level level = bench.level();
        Units units = bench.potential().units();
        double e = bench.energy();
        boolean beam = bench.scattering() != null;
        horizontal(g2, e, level != null ? BLUE : beam ? GREEN : ORANGE, 2, level == null && !beam);
        FontMetrics fm = g2.getFontMetrics();
        float y = (float) screenY(e);
        right(g2, (level != null ? level.name(units) + ", " : "") + "E = " + Scale.number(e)
                + (units.energy().isEmpty() ? "" : " " + units.energy()),
                y - fm.getHeight() < getActiveBounds().y ? y + fm.getAscent() + 2 : y - 3);
    }

    private void right(Graphics2D g2, String text, float y) {
        Rectangle frame = getActiveBounds();
        double wall = Math.min(frame.x + frame.width, screenX(Math.min(getWorld().getMaxX(), bench.potential().wall())));
        g2.drawString(text, (float) wall - g2.getFontMetrics().stringWidth(text) - 6, y);
    }
}
