package edu.cnu.mdi.central.view;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.util.List;
import java.util.Locale;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Measured;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.central.model.Shell;
import edu.cnu.mdi.central.model.Units;
import edu.cnu.mdi.ui.fonts.Fonts;

/** Draws the levels as short lines, higher for more energy, in columns for s, p, d and so on. */
final class LevelsPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int REACH = 6;

    private final transient Workbench bench;
    private boolean even;
    private boolean shells;

    LevelsPanel(Workbench bench) {
        this.bench = bench;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(300, 200));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(at(e.getX(), e.getY()) != null ? Cursor.HAND_CURSOR
                        : Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mousePressed(MouseEvent e) {
                Level level = at(e.getX(), e.getY());
                if (level != null && SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger()) {
                    bench.select(level);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void setEven(boolean on) {
        even = on;
        repaint();
    }

    void setShells(boolean on) {
        shells = on;
        repaint();
    }

    private Rectangle frame() {
        int left = even ? 14 : 62;
        return new Rectangle(left, 12, Math.max(10, getWidth() - left - 12), Math.max(10, getHeight() - 12 - 34));
    }

    /** The range of energies shown, with zero in it if that is where the particle gets away. */
    private Scale scale() {
        List<Level> all = bench.levels();
        double low = all.get(0).energy();
        double high = bench.potential().confines() ? all.get(all.size() - 1).energy() : 0;
        boolean quarks = bench.potential().kind() == Kind.QUARKS;
        if (!bench.measured().isEmpty()) {
            low = Math.min(low, bench.measured().stream().mapToDouble(Measured::energy).min().getAsDouble());
            if (quarks) {
                // What was measured is at the bottom, and the levels go on far above it.
                double top = bench.measured().stream().mapToDouble(Measured::energy).max().getAsDouble();
                high = Math.min(high, top + 0.35 * (top - low));
            }
        }
        double room = 0.04 * (high - low);
        return Scale.around(bench.potential().confines() && !quarks ? 0 : low - room, high + room, 6);
    }

    /** How far up each level goes, from 0 to 1. */
    private double[] heights() {
        List<Level> all = bench.levels();
        double[] up = new double[all.size()];
        if (even) {
            for (int i = 1; i < up.length; i++) {
                up[i] = up[i - 1] + (Radial.same(all.get(i - 1), all.get(i)) ? 0 : 1);
            }
            double most = up[up.length - 1] + 1;
            for (int i = 0; i < up.length; i++) {
                up[i] = (up[i] + 0.5) / most;
            }
        } else {
            Scale scale = scale();
            for (int i = 0; i < up.length; i++) {
                up[i] = (all.get(i).energy() - scale.low()) / (scale.high() - scale.low());
            }
        }
        return up;
    }

    private static double y(Rectangle frame, double up) {
        return frame.y + frame.height * (1 - up);
    }

    private static double column(Rectangle frame, int l) {
        return frame.x + frame.width * (l + 0.5) / (Radial.MOST_L + 1);
    }

    /** Levels with the spin the same way round as the particle go on the left, and the others on the right. */
    private static double offset(Rectangle frame, int l, int twoJ) {
        return twoJ == 0 || l == 0 ? 0 : (twoJ > 2 * l ? -0.22 : 0.22) * frame.width / (Radial.MOST_L + 1);
    }

    private static double center(Rectangle frame, Level level) {
        return column(frame, level.l()) + offset(frame, level.l(), level.twoJ());
    }

    private static boolean beside(Level a, Level b) {
        return a.l() == b.l() && a.twoJ() == b.twoJ();
    }

    /** A line across each wide gap, with the number of particles that fit in below it. */
    private void drawShells(Graphics2D g2, Rectangle frame) {
        double[] up = heights();
        FontMetrics fm = g2.getFontMetrics();
        for (Shell shell : Shell.of(bench.levels())) {
            double below = 0;
            double above = 1;
            for (int i = 0; i < up.length; i++) {
                double e = bench.levels().get(i).energy();
                below = e == shell.low() ? up[i] : below;
                above = e == shell.high() ? up[i] : above;
            }
            double y = y(frame, 0.5 * (below + above));
            String text = String.valueOf(shell.count());
            g2.setColor(WavePlot.GREEN);
            g2.setStroke(WavePlot.stroke(1, true));
            g2.draw(new Line2D.Double(frame.x, y, frame.x + frame.width - fm.stringWidth(text) - 10.0, y));
            g2.drawString(text, frame.x + frame.width - fm.stringWidth(text) - 5f, (float) y + fm.getAscent() / 2f - 1);
        }
        g2.setStroke(WavePlot.stroke(1, false));
    }

    /** Where a level is drawn. */
    Point place(Level level) {
        Rectangle frame = frame();
        return new Point((int) center(frame, level),
                (int) Math.round(y(frame, heights()[bench.levels().indexOf(level)])));
    }

    private Level at(int px, int py) {
        if (bench.levels().isEmpty()) {
            return null;
        }
        Rectangle frame = frame();
        double[] up = heights();
        Level best = null;
        double least = REACH + 0.5;
        for (int i = 0; i < up.length; i++) {
            Level level = bench.levels().get(i);
            double away = Math.abs(y(frame, up[i]) - py);
            if (Math.abs(center(frame, level) - px) < (level.twoJ() == 0 ? 0.5 : 0.22) * frame.width / (Radial.MOST_L + 1) && away < least) {
                least = away;
                best = level;
            }
        }
        return best;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(Fonts.mediumFont);
            draw(g2);
        } finally {
            g2.dispose();
        }
    }

    private void draw(Graphics2D g2) {
        Rectangle frame = frame();
        FontMetrics fm = g2.getFontMetrics();
        for (int l = 0; l <= Radial.MOST_L; l++) {
            g2.setColor(l == bench.l() ? WavePlot.BLUE : WavePlot.DARK);
            g2.setFont(Fonts.mediumFont.deriveFont(l == bench.l() ? Font.BOLD : Font.PLAIN));
            String name = Level.letter(l) + ", \u2113 = " + l;
            if (fm.stringWidth(name) > frame.width / (Radial.MOST_L + 1) - 4) {
                name = Level.letter(l);
            }
            g2.drawString(name, (float) column(frame, l) - g2.getFontMetrics().stringWidth(name) / 2f,
                    frame.y + frame.height + fm.getAscent() + 8);
        }
        g2.setFont(Fonts.mediumFont);
        g2.setColor(new Color(0xa0aec0));
        g2.draw(frame);
        if (bench.levels().isEmpty()) {
            return;
        }
        Units units = bench.potential().units();
        if (!even) {
            Scale scale = scale();
            for (int i = 0; i <= scale.steps(); i++) {
                double e = scale.low() + i * scale.step();
                double y = y(frame, i / (double) scale.steps());
                g2.setColor(new Color(0xedf2f7));
                g2.draw(new Line2D.Double(frame.x + 1.0, y, frame.x + frame.width - 1.0, y));
                String label = String.format(Locale.US, "%." + scale.decimals() + "f", e).replace('-', '\u2212')
                        .replaceFirst("^\u2212(0(\\.0*)?)$", "$1");
                g2.setColor(WavePlot.GRAY);
                g2.drawString(label, frame.x - fm.stringWidth(label) - 5f, (float) y + fm.getAscent() / 2f - 1);
            }
            if (!units.energy().isEmpty()) {
                g2.drawString(units.energy(), 4, frame.y + fm.getAscent() + 14);
            }
        }
        if (shells) {
            drawShells(g2, frame);
        }
        g2.clipRect(frame.x, 0, frame.width, frame.y + frame.height);
        double[] up = heights();
        double half = 0.36 * frame.width / (Radial.MOST_L + 1);
        Level shown = bench.level();
        double shownY = shown == null ? Double.NaN : place(shown).y;
        for (int i = 0; i < up.length; i++) {
            Level level = bench.levels().get(i);
            if (up[i] > 1) {
                continue;
            }
            boolean chosen = level == shown;
            boolean partner = shown != null && Radial.same(level, shown);
            double x = center(frame, level);
            double wide = half * (level.twoJ() == 0 ? 1 : 0.5);
            double y = y(frame, up[i]);
            g2.setColor(partner ? WavePlot.BLUE : WavePlot.GRAY);
            g2.setStroke(WavePlot.stroke(chosen ? 4 : 2, false));
            g2.draw(new Line2D.Double(x - wide, y, x + wide, y));
            // The name goes above the line, so there must be no other line there.
            boolean clear = shown == null || !beside(shown, level) || Math.abs(y - shownY) >= fm.getHeight() - 1;
            for (int j = i + 1; j < up.length; j++) {
                clear &= !beside(bench.levels().get(j), level) || y - y(frame, up[j]) >= fm.getAscent() + 2;
            }
            if (chosen || clear) {
                String name = level.name(units);
                float base = y - fm.getHeight() < frame.y ? (float) y + fm.getAscent() + 2 : (float) y - 4;
                float left = (float) x - fm.stringWidth(name) / 2f;
                if (shells && !even) {
                    // So that the line of a shell does not go through the name.
                    java.awt.Color ink = g2.getColor();
                    g2.setColor(getBackground());
                    g2.fill(new Rectangle((int) left - 1, (int) base - fm.getAscent() + 3, fm.stringWidth(name) + 2,
                            fm.getAscent() - 2));
                    g2.setColor(ink);
                }
                g2.drawString(name, left, base);
            }
        }
        if (!even) {
            for (Measured m : bench.measured()) {
                double x = column(frame, m.l()) + offset(frame, m.l(), m.twoJ()) + half * (m.twoJ() == 0 ? 1 : 0.5) + 3;
                Scale scale = scale();
                double y = y(frame, (m.energy() - scale.low()) / (scale.high() - scale.low()));
                g2.setColor(WavePlot.ORANGE);
                g2.setStroke(WavePlot.stroke(1.5f, false));
                g2.draw(new java.awt.geom.Ellipse2D.Double(x - 3.5, y - 3.5, 7, 7));
            }
        }
        if (shown == null) {
            Scale scale = scale();
            double y = y(frame, (bench.energy() - scale.low()) / (scale.high() - scale.low()));
            if (!even && y > frame.y && y < frame.y + frame.height) {
                g2.setColor(WavePlot.ORANGE);
                g2.setStroke(WavePlot.stroke(2, true));
                double x = column(frame, bench.l()) + offset(frame, bench.l(), bench.twoJ());
                g2.draw(new Line2D.Double(x - half, y, x + half, y));
            }
        }
    }
}
