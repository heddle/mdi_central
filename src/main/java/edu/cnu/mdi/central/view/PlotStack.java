package edu.cnu.mdi.central.view;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import javax.swing.JPanel;

import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.PartialWave;
import edu.cnu.mdi.central.model.Wave;

/** The energies, the radial wave u, and either R or the chance of each distance, on the same r axis. */
final class PlotStack extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int POINTS = 1000;

    private final transient Workbench bench;
    final EnergyPlot energies;
    final WavePlot wave = new WavePlot("", "u = rR");
    final WavePlot below = new WavePlot("r", "R");
    private transient Scale rScale;
    private transient Scale energyScale;
    private boolean shownChance;

    PlotStack(Workbench bench) {
        super(new GridBagLayout());
        this.bench = bench;
        energies = new EnergyPlot(bench);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weightx = 1;
        c.gridx = 0;
        c.weighty = 1.35;
        add(energies.panel(), c);
        c.weighty = 1;
        add(wave.panel(), c);
        add(below.panel(), c);
        // The layout shares out only the space left over, so the plots must not ask for any.
        for (java.awt.Component child : getComponents()) {
            child.setPreferredSize(new java.awt.Dimension(300, 100));
        }
        for (WavePlot plot : List.of(wave, below)) {
            plot.setDecorations(g -> {
                if (plot == below && bench.chance() && bench.wave().isBound()) {
                    shade(g);
                }
                plot.horizontal(g, 0, new Color(0xcbd5e0), 1, false);
                Potential v = bench.potential();
                if (v.wall() < Double.POSITIVE_INFINITY || v.kind() == edu.cnu.mdi.central.model.Kind.WELL) {
                    plot.vertical(g, v.size(), new Color(0xcbd5e0), 1, true);
                }
            }, g -> { });
        }
        update();
    }

    void update() {
        Potential v = bench.potential();
        Wave w = bench.wave();
        boolean beam = bench.scattering() != null;
        // The axes keep still under the mouse.
        if (!bench.dragging() || rScale == null) {
            rScale = rScale(w);
            energyScale = energyScale();
        }
        String length = v.units().length();
        String energy = v.units().energy();
        below.getParameters().setXLabel(length.isEmpty() ? "r" : "r (" + length + ")");
        energies.getParameters().setYLabel(energy.isEmpty() ? "Energy" : "Energy (" + energy + ")");
        energies.setScales(rScale, energyScale);
        double high = Math.min(rScale.high(), v.wall() * (1 - 1e-9));
        List<WavePlot.Trace> traces = new ArrayList<>();
        if (bench.l() > 0) {
            traces.add(sample(v::at, high, WavePlot.GRAY, true));
        }
        traces.add(sample(bench::effective, high, WavePlot.DARK, false));
        energies.setTraces(traces);
        if (bench.l() > 0) {
            energies.setNames("V", bench.twoJ() == 0
                    ? "V + \u0127\u00b2\u2113(\u2113+1)/2mr\u00b2, \u2113 = " + bench.l()
                    : "Effective V, \u2113 = " + bench.l() + ", j = " + bench.twoJ() + "/2");
        } else {
            energies.setNames();
        }

        Color color = w.isBound() ? WavePlot.BLUE : beam ? WavePlot.GREEN : WavePlot.ORANGE;
        // A trial runs off, so only the part before that is worth fitting in.
        double last = w.isBound() || beam ? Double.POSITIVE_INFINITY : Math.max(w.turningPoint(), 0.1 * rScale.high());
        double room = w.isBound() || beam ? 0.06 : 0.25;
        WavePlot.Trace u = sample(w::u, high, color, false);
        wave.setScales(rScale, yScale(u, last, room, false));
        if (beam && bench.scattering().hasTotal()) {
            wave.setTraces(List.of(u, sample(((PartialWave) w)::free, high, WavePlot.GRAY, true)));
            wave.setNames("u", "u without V");
        } else {
            wave.setTraces(List.of(u));
            wave.setNames();
        }
        WavePlot.Trace lower = sample(bench.chance() ? r -> w.u(r) * w.u(r) : w::value, high, color, false);
        below.getParameters().setYLabel(bench.chance() ? "u\u00b2" : "R");
        below.setScales(rScale, yScale(lower, last, room, bench.chance()));
        below.setTraces(List.of(lower));
        if (bench.chance() && w.isBound()) {
            below.setNames("u\u00b2, shaded where E < effective V");
        } else {
            below.setNames();
        }
        if (bench.chance() != shownChance) {
            shownChance = bench.chance();
            below.placeBoxesAfresh();
        }
    }

    void placeBoxesAfresh() {
        for (WavePlot plot : List.of(energies, wave, below)) {
            plot.placeBoxesAfresh();
        }
    }

    /** Points along a function, on both sides of the place where the potential may jump. */
    private WavePlot.Trace sample(DoubleUnaryOperator f, double high, Color color, boolean dashed) {
        double jump = bench.potential().size();
        java.util.TreeSet<Double> places = new java.util.TreeSet<>();
        for (int i = 0; i <= POINTS; i++) {
            // Closer together near the center.
            double t = i / (double) POINTS;
            places.add(high * Math.max(1e-6, t * t * 0.5 + t * 0.5));
        }
        if (jump < high) {
            places.add(jump * (1 - 1e-9));
            places.add(jump * (1 + 1e-9));
        }
        double[] x = places.stream().mapToDouble(Double::doubleValue).toArray();
        double[] y = java.util.Arrays.stream(x).map(f).toArray();
        return new WavePlot.Trace(x, y, color, 2, dashed);
    }

    /** Shades the chance of being where the energy is below the effective potential. */
    private void shade(Graphics2D g) {
        g.setColor(new Color(WavePlot.BLUE.getRed(), WavePlot.BLUE.getGreen(), WavePlot.BLUE.getBlue(), 70));
        WavePlot.Trace line = below.traces().get(0);
        double zero = below.screenY(0);
        for (int i = 0; i + 1 < line.x().length; i++) {
            double a = line.x()[i];
            double b = line.x()[i + 1];
            if (bench.effective(0.5 * (a + b)) > bench.energy()) {
                // Whole pixels, so that the slices neither overlap nor leave gaps.
                double left = Math.rint(below.screenX(a));
                double right = Math.rint(below.screenX(b));
                Path2D slice = new Path2D.Double();
                slice.moveTo(left, zero);
                slice.lineTo(left, below.screenY(line.y()[i]));
                slice.lineTo(right, below.screenY(line.y()[i + 1]));
                slice.lineTo(right, zero);
                slice.closePath();
                g.fill(slice);
            }
        }
    }

    /** Far enough to hold nearly all of a bound state, or for a trial to be seen running off. */
    private Scale rScale(Wave w) {
        double wall = w.potential().wall();
        if (wall < Double.POSITIVE_INFINITY) {
            return Scale.around(0, 1.05 * wall, 10);
        }
        double size = w.potential().size();
        if (bench.scattering() != null) {
            double length = 2 * Math.PI / bench.scattering().k();
            double range = w.potential().range();
            // Two waves past the potential, but a slow wave would make the potential too thin to see.
            return Scale.around(0, bench.scattering().hasTotal()
                    ? Math.min(12 * range, Math.max(2 * range, 1.3 * range + 2 * length)) : closest(w) + 5 * length, 10);
        }
        double far = w.isBound() ? 1.1 * bench.state().within(0.9999) : 2 * Math.max(w.turningPoint(), size);
        // A barely bound state is so wide that the potential itself would be too thin to see.
        return Scale.around(0, Math.min(60 * size * (w.potential().kind() == edu.cnu.mdi.central.model.Kind.COULOMB ? 10 : 1),
                Math.max(far, 1.3 * size)), 10);
    }

    /** How close a push lets the particle come. */
    private double closest(Wave w) {
        Potential v = w.potential();
        return v.repels() ? -v.values().get(0) * v.units().coulomb() / w.energy() : 0;
    }

    private Scale energyScale() {
        Potential v = bench.potential();
        List<Level> mine = bench.mine();
        double e = bench.energy();
        if (bench.scattering() != null) {
            double depth = v.kind() == edu.cnu.mdi.central.model.Kind.WELL
                    || v.kind() == edu.cnu.mdi.central.model.Kind.WOODS_SAXON ? v.values().get(0) : 0;
            // A hard ball is far higher than anything of interest.
            double low = depth > 0 ? -1.1 * depth : v.repels() ? 0 : -e;
            // Room above the line for its label and the legend.
            return Scale.around(low, Math.max(Math.max(1.4 * e, -0.35 * low), Math.min(-1.1 * depth, 6 * e)), 6);
        }
        switch (v.kind()) {
        case COULOMB, SCREENED -> {
            // It has no bottom, so what is shown depends on the energy.
            double lowest = mine.isEmpty() ? e : Math.min(e, mine.get(0).energy());
            double low = 1.4 * Math.max(lowest, 6 * e);
            return Scale.around(low, -0.4 * low, 6);
        }
        case WELL, WOODS_SAXON, NUCLEUS -> {
            double depth = Math.abs(v.values().get(0));
            return Scale.around(Math.min(-1.1 * depth, 1.05 * e), (v.repels() ? 1.1 : 0.35) * depth, 6);
        }
        case QUARKS -> {
            // The levels are far above zero but close to each other.
            double high = Math.max(e, mine.get(Math.min(2, mine.size() - 1)).energy());
            double low = Math.min(e, bench.levels().get(0).energy());
            double room = Math.max(high - low, 0.1 * (bench.levels().get(bench.levels().size() - 1).energy() - low));
            return Scale.around(low - 0.6 * room, high + 0.4 * room, 6);
        }
        default -> {
            double high = Math.max(e, mine.get(Math.min(2, mine.size() - 1)).energy());
            return Scale.around(0, 1.2 * high, 6);
        }
        }
    }

    /** Fits everything up to a place, with some room to spare. */
    private static Scale yScale(WavePlot.Trace line, double last, double share, boolean positive) {
        double least = 0;
        double most = 0;
        for (int i = 0; i < line.x().length; i++) {
            if (!Double.isNaN(line.y()[i]) && line.x()[i] <= last) {
                least = Math.min(least, line.y()[i]);
                most = Math.max(most, line.y()[i]);
            }
        }
        double room = Math.max(most - least, 1e-6) * share;
        return Scale.around(positive ? 0 : least - room, most + room, 4);
    }

    void shutDown() {
        for (WavePlot plot : List.of(energies, wave, below)) {
            plot.shutDown();
        }
    }
}
