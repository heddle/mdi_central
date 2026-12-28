package edu.cnu.mdi.central.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Solves the radial equation for u = rR.
 *
 * <p>With r = exp(x) and u = \u221ar f it becomes f\u2033 = q f, where q = (l + \u00bd)\u00b2 + r\u00b2(V \u2212 E)/(\u0127\u00b2/2m).
 * That has nothing singular at the center, and even steps in x reach very far out. Each step is the exponential of a
 * matrix (a Magnus method), so it is right to fourth order whether f wiggles or grows.
 *
 * <p>The number of zeros of the solution that starts well at the center is the number of levels below its energy, so
 * halving an interval on that number finds every level.
 */
public final class Radial {

    /** The highest angular momentum that levels are looked for at. */
    public static final int MOST_L = 6;
    /** The most levels looked for at each angular momentum. */
    private static final int MOST_NODES = 7;

    private static final int PER_UNIT = 100;
    static final double H = 1.0 / PER_UNIT;
    /** How far the steps go in and out from the size of the potential, in powers of e. */
    private static final int IN = 18;
    private static final int OUT = 15;
    /** How far to follow a wave that dies away, in powers of e. */
    private static final double FADED = 22;
    private static final double GAUSS = Math.sqrt(3) / 6;

    private final Potential potential;
    /** The ends of the steps. */
    final double[] r;
    /** Two points inside each step, and r\u00b2 and r\u00b2V/(\u0127\u00b2/2m) at each. */
    final double[] inner;
    private final double[] square;
    private final double[] pull;
    /** The same for the part that depends on spin, for each unit of twice L\u00b7S. */
    private final double[] spin;

    /** What a wave with one l and j feels: (l + \u00bd)\u00b2 and r\u00b2V/(\u0127\u00b2/2m). */
    private record Way(double turn, double[] pull) {
    }

    public Radial(Potential potential) {
        this.potential = potential;
        double size = potential.size();
        int steps = PER_UNIT * (potential.wall() < Double.POSITIVE_INFINITY ? IN : IN + OUT);
        r = new double[steps + 1];
        inner = new double[2 * steps];
        square = new double[2 * steps];
        pull = new double[2 * steps];
        spin = new double[2 * steps];
        for (int i = 0; i <= steps; i++) {
            r[i] = size * Math.exp((i - IN * PER_UNIT) * H);
        }
        for (int i = 0; i < inner.length; i++) {
            inner[i] = size * Math.exp((i / 2 + 0.5 + (i % 2 == 0 ? -GAUSS : GAUSS) - IN * PER_UNIT) * H);
            square[i] = inner[i] * inner[i] / potential.kinetic();
            pull[i] = square[i] * potential.at(inner[i]);
            spin[i] = square[i] * potential.spin(inner[i]);
        }
    }

    public Potential potential() {
        return potential;
    }

    /** The function q halfway along a step, near enough. */
    private double q(int step, Way way, double energy) {
        return way.turn + 0.5 * (way.pull[2 * step] + way.pull[2 * step + 1] - energy * (square[2 * step] + square[2 * step + 1]));
    }

    /**
     * One step of f and f\u2032. The four numbers of the matrix go into the array.
     */
    private void matrix(int step, Way way, double energy, double[] m) {
        double q1 = way.turn + way.pull[2 * step] - energy * square[2 * step];
        double q2 = way.turn + way.pull[2 * step + 1] - energy * square[2 * step + 1];
        double a = Math.sqrt(3) / 12 * H * H * (q1 - q2);
        double b = H;
        double c = 0.5 * H * (q1 + q2);
        double s = a * a + b * c;
        double even;
        double odd;
        if (Math.abs(s) < 0.05) {
            even = 1 + s / 2 * (1 + s / 12 * (1 + s / 30 * (1 + s / 56 * (1 + s / 90))));
            odd = 1 + s / 6 * (1 + s / 20 * (1 + s / 42 * (1 + s / 72 * (1 + s / 110))));
        } else if (s > 0) {
            double k = Math.sqrt(s);
            even = Math.cosh(k);
            odd = Math.sinh(k) / k;
        } else {
            double k = Math.sqrt(-s);
            even = Math.cos(k);
            odd = Math.sin(k) / k;
        }
        m[0] = even + a * odd;
        m[1] = b * odd;
        m[2] = c * odd;
        m[3] = even - a * odd;
    }

    /** Where to stop following a wave: a wall, or far enough into where it cannot go for it to have died away. */
    private int end(Way way, double energy) {
        int last = r.length - 2;
        if (potential.wall() < Double.POSITIVE_INFINITY) {
            return r.length - 1;
        }
        // Far out q grows, so once it is large and the wave has faded there is no way back.
        double faded = 0;
        for (int i = turning(way, energy); i <= last; i++) {
            double q = q(i, way, energy);
            // A step this steep would overflow.
            if (q * H * H > 25) {
                return i;
            }
            faded += Math.sqrt(Math.max(0, q)) * H;
            if (faded > FADED) {
                return i;
            }
        }
        return last + 1;
    }

    /** The step after the outermost one where the energy is above the effective potential. */
    private int turning(Way way, double energy) {
        for (int i = r.length - 2; i >= 0; i--) {
            if (q(i, way, energy) < 0) {
                return i + 1;
            }
        }
        return IN * PER_UNIT;
    }

    private Way way(int l, int twoJ) {
        int along = Potential.turning(l, twoJ);
        double[] all = pull;
        if (along != 0 && potential.kind().spins()) {
            all = new double[pull.length];
            for (int i = 0; i < all.length; i++) {
                all[i] = pull[i] + along * spin[i];
            }
        }
        return new Way((l + 0.5) * (l + 0.5), all);
    }

    /** The number of levels below an energy, or a number above the limit if there are more than that. */
    int below(int l, double energy, int limit) {
        return below(way(l, 0), energy, limit);
    }

    private int below(Way way, double energy, int limit) {
        int end = end(way, energy);
        double[] m = new double[4];
        double f = 1;
        double g = Math.sqrt(way.turn);
        int zeros = 0;
        for (int i = 0; i < end; i++) {
            matrix(i, way, energy, m);
            double next = m[0] * f + m[1] * g;
            g = m[2] * f + m[3] * g;
            if (next < 0 != f < 0 && ++zeros > limit) {
                return zeros;
            }
            f = next;
            if (Math.abs(f) + Math.abs(g) > 1e200) {
                f *= 1e-200;
                g *= 1e-200;
            }
        }
        return zeros;
    }

    /** The lowest value of the effective potential, taken a little low so that every level is above it. */
    private static double floor(Way way, double[] square) {
        double low = Double.POSITIVE_INFINITY;
        for (int i = 0; i < square.length; i++) {
            low = Math.min(low, (way.turn + way.pull[i]) / square[i]);
        }
        return low;
    }

    /** The first levels of one angular momentum, lowest first. */
    List<Level> levels(int l, int most) {
        return levels(l, 0, most);
    }

    /** The first levels of one l and j, lowest first. */
    List<Level> levels(int l, int twoJ, int most) {
        Way way = way(l, twoJ);
        double floor = floor(way, square);
        double unit = potential.kinetic() / (potential.size() * potential.size());
        double top;
        if (potential.confines()) {
            double reach = unit;
            while (below(way, floor + reach, most) < most) {
                reach *= 2;
            }
            top = floor + reach;
        } else {
            top = -1e-9 * unit;
        }
        List<Level> found = new ArrayList<>();
        int count = floor < top ? Math.min(most, below(way, top, most)) : 0;
        double from = floor;
        for (int n = 0; n < count; n++) {
            double low = from;
            double high = top;
            while (true) {
                double mid = 0.5 * (low + high);
                if (mid <= low || mid >= high) {
                    break;
                }
                // Close to zero, halve the power of ten instead, or a barely bound level would take very long.
                if (!potential.confines() && low < 100 * high) {
                    mid = -Math.sqrt(low * high);
                }
                if (mid <= low || mid >= high || high - low < 1e-14 * Math.max(Math.abs(mid), 1e-3 * unit)) {
                    break;
                }
                if (below(way, mid, n) > n) {
                    high = mid;
                } else {
                    low = mid;
                }
            }
            from = low;
            found.add(new Level(l, n, twoJ, 0.5 * (low + high)));
        }
        return found;
    }

    /**
     * The levels, lowest first, and no gaps: any that are left out are above all of these.
     */
    public List<Level> levels() {
        List<List<Level>> all = IntStream.rangeClosed(0, MOST_L + 1).boxed()
                .flatMap(l -> ways(l).stream().map(j -> new int[] { l, j })).toList().parallelStream()
                .map(v -> levels(v[0], v[1], v[0] > MOST_L ? 1 : MOST_NODES + 1)).toList();
        double cut = Double.POSITIVE_INFINITY;
        for (List<Level> some : all) {
            if (!some.isEmpty() && some.get(0).l() > MOST_L) {
                cut = Math.min(cut, some.get(0).energy());
            } else if (some.size() > MOST_NODES) {
                cut = Math.min(cut, some.get(MOST_NODES).energy());
            }
        }
        List<Level> kept = new ArrayList<>();
        double limit = cut < Double.POSITIVE_INFINITY ? cut - 1e-7 * Math.abs(cut) : cut;
        for (List<Level> some : all) {
            some.stream().filter(level -> level.l() <= MOST_L && level.energy() < limit).forEach(kept::add);
        }
        kept.sort(Comparator.comparingDouble(Level::energy));
        // Levels that are equal but for rounding go in order of l.
        for (int i = 1; i < kept.size(); i++) {
            for (int j = i; j > 0 && same(kept.get(j - 1), kept.get(j)) && kept.get(j - 1).l() > kept.get(j).l(); j--) {
                Collections.swap(kept, j - 1, j);
            }
        }
        return List.copyOf(kept);
    }

    /** Twice each j there is for an l, highest first, or only 0 if the spin does not matter. */
    public List<Integer> ways(int l) {
        return !potential.kind().spins() ? List.of(0) : l == 0 ? List.of(1) : List.of(2 * l + 1, 2 * l - 1);
    }

    /** Whether two energies are equal as far as this method can tell. */
    public static boolean same(Level a, Level b) {
        return Math.abs(a.energy() - b.energy()) < 1e-7 * Math.max(Math.abs(a.energy()), Math.abs(b.energy()));
    }

    /** The state of a level, scaled so that the total probability is 1. */
    public RadialWave state(Level level) {
        Way way = way(level.l(), level.twoJ());
        double energy = level.energy();
        int end = end(way, energy);
        int match = Math.max(1, Math.min(end - 1, turning(way, energy)));
        double[] f = new double[end + 1];
        double[] g = new double[end + 1];
        outward(way, energy, match, f, g);
        double middle = f[match];
        double slope = g[match];
        boolean wall = potential.wall() < Double.POSITIVE_INFINITY;
        f[end] = wall ? 0 : 1;
        g[end] = wall ? -1 : -Math.sqrt(Math.max(0, q(end - 1, way, energy)));
        double[] m = new double[4];
        for (int i = end - 1; i >= match; i--) {
            matrix(i, way, energy, m);
            // The matrix has determinant 1, so its inverse only swaps and changes signs.
            f[i] = m[3] * f[i + 1] - m[1] * g[i + 1];
            g[i] = m[0] * g[i + 1] - m[2] * f[i + 1];
            shrink(f, g, i, end);
        }
        // Whichever of the value and the slope is not close to zero sets the scale.
        double scale = Math.abs(middle) * (level.l() + 1) > Math.abs(slope) ? middle / f[match] : slope / g[match];
        for (int i = match; i <= end; i++) {
            f[i] *= scale;
            g[i] *= scale;
        }
        f[match] = middle;
        g[match] = slope;
        return new RadialWave(this, level.l(), level.twoJ(), energy, f, g, true);
    }

    /** The solution at any energy that starts well at the center. It runs away unless the energy is a level. */
    public RadialWave trial(int l, double energy) {
        return trial(l, 0, energy);
    }

    /** The same for one l and j. */
    public RadialWave trial(int l, int twoJ, double energy) {
        Way way = way(l, twoJ);
        int end = end(way, energy);
        double[] f = new double[end + 1];
        double[] g = new double[end + 1];
        outward(way, energy, end, f, g);
        return new RadialWave(this, l, twoJ, energy, f, g, false);
    }

    private void outward(Way way, double energy, int to, double[] f, double[] g) {
        double[] m = new double[4];
        f[0] = 1e-100;
        g[0] = Math.sqrt(way.turn) * f[0];
        for (int i = 0; i < to; i++) {
            matrix(i, way, energy, m);
            f[i + 1] = m[0] * f[i] + m[1] * g[i];
            g[i + 1] = m[2] * f[i] + m[3] * g[i];
            shrink(f, g, i + 1, 0);
        }
    }

    /** Scales down everything worked out so far, from one step to another, if it is getting too large. */
    private static void shrink(double[] f, double[] g, int now, int start) {
        if (Math.abs(f[now]) + Math.abs(g[now]) > 1e150) {
            for (int i = Math.min(now, start); i <= Math.max(now, start); i++) {
                f[i] *= 1e-150;
                g[i] *= 1e-150;
            }
        }
    }
}
