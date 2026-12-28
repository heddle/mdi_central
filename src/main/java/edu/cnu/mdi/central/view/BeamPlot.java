package edu.cnu.mdi.central.view;

import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.Arrays;
import java.util.Locale;

import edu.cnu.mdi.central.model.Beam;
import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Scatter;
import edu.cnu.mdi.splot.pdata.FieldData;
import edu.cnu.mdi.splot.pdata.PlotData;
import edu.cnu.mdi.splot.pdata.PlotDataException;
import edu.cnu.mdi.splot.plot.BoxPlacement;
import edu.cnu.mdi.splot.plot.PlotCanvas;
import edu.cnu.mdi.splot.plot.PlotLine;
import edu.cnu.mdi.ui.fonts.Fonts;

/** An sPlot of the wave of a beam, with the edge of the potential. */
final class BeamPlot extends PlotCanvas {

    private static final long serialVersionUID = 1L;
    /** How many times closer one can get. */
    private static final double CLOSEST = 10;

    private transient Beam beam;
    private transient Potential potential;
    private Scatter.Show show = Scatter.Show.WHOLE;
    private double most = 1;
    private transient double[] values = new double[0];

    BeamPlot() {
        super(data(1, 1), "", " ", "x");
        getParameters().setEqualScale(true).setLegendDrawing(false).setExtraDrawing(false)
                .setExtraPlacement(BoxPlacement.TOP_LEFT).setExtraFont(Fonts.mediumFont)
                .setExtraStrings("There is no telling the parts", "apart, so this is all of it.")
                .setAxesFont(Fonts.mediumFont);
        // The middle should be 0 and the ticks at round numbers, so this draws its own.
        getPlotTicks().setNumMajorTickX(0);
        getPlotTicks().setNumMajorTickY(0);
        getPlotTicks().setNumMinorTickX(0);
        getPlotTicks().setNumMinorTickY(0);
        getParameters().addPlotLine(new Edge());
    }

    private static PlotData data(double size, int points) {
        try {
            return new PlotData(new FieldData("\u03c8", -size, size, points, -size, size, points));
        } catch (PlotDataException e) {
            throw new IllegalStateException("The plot could not be set up", e);
        }
    }

    /** Shows another wave, or another side of it. */
    void setBeam(Beam newBeam, Potential newPotential, Scatter.Show newShow, double phase) {
        if (beam == null || beam.size() != newBeam.size() || beam.n() != newBeam.n()) {
            setPlotData(data(newBeam.size(), newBeam.n()));
            values = new double[newBeam.n() * newBeam.n()];
            String unit = newPotential.units().length();
            getParameters().setXLabel("z" + (unit.isEmpty() ? "" : " (" + unit + ")") + ", the way the beam goes \u2192");
        }
        boolean other = newBeam != beam || newShow != show;
        beam = newBeam;
        potential = newPotential;
        show = newShow;
        if (other) {
            findMost();
            getParameters().setZRange(-most, most)
                    .setExtraDrawing(potential.kind() == Kind.COULOMB && show == Scatter.Show.SCATTERED);
        }
        setPhase(phase);
    }

    private boolean out() {
        return show == Scatter.Show.SCATTERED && beam.reOut() != null;
    }

    private void findMost() {
        float[] re = out() ? beam.reOut() : beam.re();
        float[] im = out() ? beam.imOut() : beam.im();
        double[] sizes = new double[re.length / 7];
        for (int i = 0; i < sizes.length; i++) {
            sizes[i] = Math.hypot(re[7 * i], im[7 * i]);
        }
        Arrays.sort(sizes);
        // A few places close to the center may be far larger than all the rest.
        double large = sizes[(int) (0.985 * sizes.length)];
        most = out() ? Math.max(1e-9, large) : Math.max(1.2, large);
        if (show == Scatter.Show.CHANCE) {
            most *= most;
        }
    }

    /** Shows the wave after it has moved on by an angle. */
    void setPhase(double phase) {
        float[] re = out() ? beam.reOut() : beam.re();
        float[] im = out() ? beam.imOut() : beam.im();
        double c = Math.cos(phase);
        double s = Math.sin(phase);
        for (int i = 0; i < values.length; i++) {
            values[i] = show == Scatter.Show.CHANCE ? re[i] * re[i] + im[i] * im[i] : re[i] * c + im[i] * s;
        }
        getPlotData().getFieldData().setValues(values);
        repaint();
    }

    /** The value that gets the strongest color. */
    double most() {
        return most;
    }

    /** Zooms about the center, but not to where there is nothing to see. */
    @Override
    public void scale(double amount) {
        double width = getWorld().width;
        double all = getPlotData().xMax() - getPlotData().xMin();
        super.scale(Math.max(all / CLOSEST, Math.min(all, width * amount)) / width);
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        Rectangle frame = getActiveBounds();
        if (frame == null) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(Fonts.mediumFont);
            g2.setColor(WavePlot.DARK);
            drawTicks(g2, frame);
        } finally {
            g2.dispose();
        }
    }

    private void drawTicks(Graphics2D g2, Rectangle frame) {
        FontMetrics fm = g2.getFontMetrics();
        double size = getWorld().width / 2;
        Scale scale = Scale.around(0, size, 2);
        int count = (int) Math.floor(size / scale.step() + 1e-9);
        AffineTransform upright = g2.getTransform();
        for (int i = -count; i <= count; i++) {
            double off = 0.5 * i * scale.step() / size;
            double x = frame.getCenterX() + off * frame.width;
            double y = frame.getCenterY() - off * frame.height;
            String label = i == 0 ? "0"
                    : String.format(Locale.US, "%." + scale.decimals() + "f", i * scale.step()).replace('-', '\u2212');
            float half = fm.stringWidth(label) / 2f;
            g2.draw(new Line2D.Double(x, frame.y + frame.height, x, frame.y + frame.height - 5.0));
            g2.draw(new Line2D.Double(frame.x, y, frame.x + 5.0, y));
            g2.drawString(label, (float) x - half, frame.y + frame.height + 2f + fm.getAscent());
            g2.rotate(-Math.PI / 2, frame.x - 5.0, y);
            g2.drawString(label, frame.x - 5f - half, (float) y);
            g2.setTransform(upright);
        }
    }

    /** The edge of the potential, passed off as one of sPlot's plot lines so that it goes over the picture. */
    private final class Edge extends PlotLine {

        Edge() {
            super(BeamPlot.this);
        }

        @Override
        public void draw(Graphics2D g) {
            if (potential == null || potential.kind() == Kind.COULOMB) {
                return;
            }
            Rectangle frame = getActiveBounds();
            double across = potential.range() / getWorld().width * frame.width;
            double up = potential.range() / getWorld().height * frame.height;
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(WavePlot.DARK);
                g2.setStroke(WavePlot.stroke(1.2f, potential.kind() != Kind.WELL));
                g2.draw(new Ellipse2D.Double(frame.getCenterX() - across, frame.getCenterY() - up, 2 * across, 2 * up));
            } finally {
                g2.dispose();
            }
        }

        // The ends of a straight line, which this is not.
        @Override
        public double getX0() {
            return Double.NaN;
        }

        @Override
        public double getX1() {
            return Double.NaN;
        }

        @Override
        public double getY0() {
            return Double.NaN;
        }

        @Override
        public double getY1() {
            return Double.NaN;
        }
    }
}
