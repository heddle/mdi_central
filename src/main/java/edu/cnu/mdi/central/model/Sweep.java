package edu.cnu.mdi.central.model;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Scattering at many energies.
 *
 * @param potential the potential
 * @param points    the results, lowest energy first
 */
public record Sweep(Potential potential, List<Point> points) {

    private static final int EVEN = 160;
    private static final int MOST = 900;
    /** The largest change in a shift from one point to the next, in radians. */
    private static final double BEND = 0.2;

    /**
     * What happens at one energy.
     *
     * @param total  the total cross section
     * @param shifts the phase shifts for l from 0 to {@link Radial#MOST_L}
     * @param parts  the parts of the total cross section for the same l
     */
    public record Point(double energy, double total, double[] shifts, double[] parts) {
    }

    private static Point point(Potential v, double energy) {
        Scattering s = new Scattering(v, energy);
        return new Point(energy, s.total(), IntStream.rangeClosed(0, Radial.MOST_L).mapToDouble(s::shift).toArray(),
                IntStream.rangeClosed(0, Radial.MOST_L).mapToDouble(s::part).toArray());
    }

    /**
     * From just above zero to the highest energy given. A narrow resonance makes a shift rise by \u03c0, so it cannot hide
     * between two energies: points are put in wherever a shift changes much.
     */
    public static Sweep of(Potential v, double top) {
        List<Point> points = IntStream.rangeClosed(0, EVEN).parallel().mapToObj(i -> {
            double share = i / (double) EVEN;
            return point(v, top * Math.max(1e-6, share * share));
        }).toList();
        // The shifts of a Coulomb potential turn without end near zero, but there is nothing to find there.
        for (int round = 0; round < 30 && v.kind() != Kind.COULOMB; round++) {
            List<Double> wanted = new ArrayList<>();
            for (int i = 1; i < points.size(); i++) {
                double low = points.get(i - 1).energy();
                double high = points.get(i).energy();
                if (high - low > 1e-9 * high && bends(points.get(i - 1), points.get(i))) {
                    wanted.add(0.5 * (low + high));
                }
            }
            if (wanted.isEmpty() || points.size() + wanted.size() > MOST) {
                break;
            }
            List<Point> all = new ArrayList<>(points);
            all.addAll(wanted.parallelStream().map(e -> point(v, e)).toList());
            all.sort(java.util.Comparator.comparingDouble(Point::energy));
            points = all;
        }
        return new Sweep(v, List.copyOf(points));
    }

    private static boolean bends(Point a, Point b) {
        for (int l = 0; l < a.shifts().length; l++) {
            if (Math.abs(a.shifts()[l] - b.shifts()[l]) > BEND) {
                return true;
            }
        }
        return false;
    }
}
