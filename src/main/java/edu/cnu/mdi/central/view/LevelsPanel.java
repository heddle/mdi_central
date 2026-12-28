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

import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.central.model.Units;
import edu.cnu.mdi.ui.fonts.Fonts;

/** Draws the levels as short lines, higher for more energy, in columns for s, p, d and so on. */
final class LevelsPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int REACH = 6;

    private final transient Workbench bench;
    private boolean even;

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

    private Rectangle frame() {
        int left = even ? 14 : 62;
        return new Rectangle(left, 12, Math.max(10, getWidth() - left - 12), Math.max(10, getHeight() - 12 - 34));
    }

    /** The range of energies shown, with zero in it if that is where the particle gets away. */
    private Scale scale() {
        List<Level> all = bench.levels();
        double low = all.get(0).energy();
        double high = bench.potential().confines() ? all.get(all.size() - 1).energy() : 0;
        double room = 0.04 * (high - low);
        return Scale.around(bench.potential().confines() ? 0 : low - room, high + room, 6);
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

    /** Where a level is drawn. */
    Point place(Level level) {
        Rectangle frame = frame();
        return new Point((int) column(frame, level.l()),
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
            if (Math.abs(column(frame, level.l()) - px) < 0.5 * frame.width / (Radial.MOST_L + 1) && away < least) {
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
        double[] up = heights();
        double half = 0.36 * frame.width / (Radial.MOST_L + 1);
        Level shown = bench.level();
        double shownY = shown == null ? Double.NaN : place(shown).y;
        for (int i = 0; i < up.length; i++) {
            Level level = bench.levels().get(i);
            boolean chosen = level == shown;
            boolean partner = shown != null && Radial.same(level, shown);
            double x = column(frame, level.l());
            double y = y(frame, up[i]);
            g2.setColor(partner ? WavePlot.BLUE : WavePlot.GRAY);
            g2.setStroke(WavePlot.stroke(chosen ? 4 : 2, false));
            g2.draw(new Line2D.Double(x - half, y, x + half, y));
            // The name goes above the line, so there must be no other line there.
            boolean clear = shown == null || shown.l() != level.l() || Math.abs(y - shownY) >= fm.getHeight() - 1;
            for (int j = i + 1; j < up.length; j++) {
                clear &= bench.levels().get(j).l() != level.l() || y - y(frame, up[j]) >= fm.getAscent() + 2;
            }
            if (chosen || clear) {
                String name = level.name(units);
                float base = y - fm.getHeight() < frame.y ? (float) y + fm.getAscent() + 2 : (float) y - 4;
                g2.drawString(name, (float) x - fm.stringWidth(name) / 2f, base);
            }
        }
        if (shown == null) {
            Scale scale = scale();
            double y = y(frame, (bench.energy() - scale.low()) / (scale.high() - scale.low()));
            if (!even && y > frame.y && y < frame.y + frame.height) {
                g2.setColor(WavePlot.ORANGE);
                g2.setStroke(WavePlot.stroke(2, true));
                double x = column(frame, bench.l());
                g2.draw(new Line2D.Double(x - half, y, x + half, y));
            }
        }
    }
}
