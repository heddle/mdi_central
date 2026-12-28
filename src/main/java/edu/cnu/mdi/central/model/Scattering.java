package edu.cnu.mdi.central.model;

import java.util.Arrays;

/**
 * A beam of particles with one energy meeting a potential.
 *
 * <p>The wave is split up by angular momentum. For each one the radial equation is solved from the center to where the
 * potential is over, in the same way as in {@link Radial}, and compared with the wave there would be without the
 * potential. Far out the two differ only by a shift in phase, and the shifts give all the cross sections.
 *
 * <p>The shifts are true ones, not only up to a multiple of \u03c0. Counting the zeros of the wave tells which.
 *
 * <p>A Coulomb potential is never over. Its shifts, compared with a wave whose phase has the logarithm that is the same
 * for every l, and its cross section are known exactly.
 */
public final class Scattering {

    /** The highest angular momentum that is ever used. */
    static final int MOST_L = 300;
    /** Shifts that would change the amplitude by less than this are left out. */
    private static final double SMALL = 1e-6;
    /** How strongly a wave must have died away before it is not followed further in, in powers of e. */
    private static final double FADED = 45;
    private static final double GAUSS = Math.sqrt(3) / 6;

    private final Potential potential;
    private final double energy;
    private final double k;
    /** Half the strength of a Coulomb potential against the speed. */
    private final double eta;
    /** The ends of the steps in the logarithm of r, the lengths of the steps and r itself. */
    private final double[] r;
    private final double[] h;
    /** At two points inside each step, r\u00b2(V \u2212 E)/(\u0127\u00b2/2m). */
    private final double[] pull;
    /** The same without the potential. */
    private final double[] bare;
    private final double[] shifts;

    /**
     * @param energy above zero, and not above {@link #mostEnergy}
     */
    public Scattering(Potential potential, double energy) {
        if (!potential.scatters() || !(energy > 0) || !(energy < Double.POSITIVE_INFINITY)) {
            throw new IllegalArgumentException("Nothing scatters at this energy.");
        }
        this.potential = potential;
        this.energy = energy;
        k = Math.sqrt(energy / potential.kinetic());
        eta = isCoulomb() ? strength() / (2 * k * potential.kinetic()) : 0;
        r = places();
        h = new double[r.length - 1];
        pull = new double[2 * h.length];
        bare = new double[2 * h.length];
        for (int i = 0; i < h.length; i++) {
            h[i] = Math.log(r[i + 1] / r[i]);
            for (int side = 0; side < 2; side++) {
                double at = r[i] * Math.exp(h[i] * (0.5 + (side == 0 ? -GAUSS : GAUSS)));
                bare[2 * i + side] = -at * at * k * k;
                pull[2 * i + side] = bare[2 * i + side] + at * at * potential.at(at) / potential.kinetic();
            }
        }
        shifts = isCoulomb() ? coulombShifts() : shifts();
    }

    /** The highest energy that is worked out for a potential. Above it there would be too many waves to add up. */
    public static double mostEnergy(Potential v) {
        double most = switch (v.kind()) {
            case SCREENED -> 15;
            case COULOMB -> 20;
            default -> 40;
        } / v.range();
        return v.kinetic() * most * most;
    }

    /** A handy range of energies to look at. */
    public static double usualEnergy(Potential v) {
        // From the usual numbers, so that it stays where it is as they are changed.
        double size = 5 / Potential.usual(v.units(), v.kind()).size();
        double top = Math.min(v.kinetic() * size * size, mostEnergy(v));
        return new java.math.BigDecimal(top).round(new java.math.MathContext(1, java.math.RoundingMode.DOWN)).doubleValue();
    }

    private boolean isCoulomb() {
        return potential.kind() == Kind.COULOMB;
    }

    /** What r times the potential energy is close to the center. */
    private double strength() {
        return -potential.values().get(0) * potential.units().coulomb();
    }

    /** Where the potential is over, as far as the shifts can tell. */
    private double over() {
        double speed = 2 * k * potential.kinetic();
        double depth = Math.abs(potential.values().get(0));
        return switch (potential.kind()) {
            case WELL -> potential.size();
            case WOODS_SAXON -> {
                double soft = potential.values().get(2);
                yield potential.size() + soft * Math.log(1e11 * Math.max(1, depth * soft / speed));
            }
            case SCREENED -> potential.range() * Math.log(1e11 * Math.max(1, Math.abs(strength()) / speed));
            // Well past the turning point of every wave that a picture needs.
            default -> (2 * coulombView() * Math.sqrt(2) + 110 + 4 * Math.abs(eta)) / k;
        };
    }

    /** How far out a picture of a Coulomb wave goes, times the wave number: well past the closest approach. */
    double coulombView() {
        return Math.max(40, 5 * Math.abs(eta));
    }

    /** Steps that are even in the logarithm of r, but never long compared with the waves or a soft edge. */
    private double[] places() {
        double size = potential.size();
        double end = over();
        double soft = potential.kind() == Kind.WOODS_SAXON ? 0.25 * potential.values().get(2) : Double.POSITIVE_INFINITY;
        double[] out = new double[256];
        int n = 0;
        for (double at = size; at < end * (1 - 1e-9);) {
            if (n == out.length) {
                out = Arrays.copyOf(out, 2 * n);
            }
            double step = Math.min(step(at), Math.min(soft / at, 1));
            at = Math.min(end, at * Math.exp(step));
            out[n++] = at;
        }
        double[] in = new double[4096];
        int m = 0;
        for (double at = size; at > size * 1e-8; m++) {
            if (m == in.length) {
                in = Arrays.copyOf(in, 2 * m);
            }
            in[m] = at;
            at *= Math.exp(-Math.min(step(at), soft / at));
        }
        double[] all = new double[m + n];
        for (int i = 0; i < m; i++) {
            all[i] = in[m - 1 - i];
        }
        System.arraycopy(out, 0, all, m, n);
        return all;
    }

    private double step(double at) {
        // A step may end where the potential jumps, so look on both sides.
        double v = Math.max(Math.abs(potential.at(at * (1 - 1e-9))), Math.abs(potential.at(at * (1 + 1e-9))));
        double wiggles = at * Math.sqrt((energy + v) / potential.kinetic());
        double close = at < 1e-3 * potential.size() ? 0.04 : 0.01;
        return Math.min(close, 0.12 / wiggles);
    }

    private static double q(double[] pull, int step, double turn) {
        return turn + 0.5 * (pull[2 * step] + pull[2 * step + 1]);
    }

    /** Where to start following a wave: well inside where it cannot go, if there is such a place. */
    private int start(double[] pull, double turn) {
        int free = 0;
        while (free < h.length && q(pull, free, turn) >= 0) {
            free++;
        }
        double faded = 0;
        for (int i = free - 1; i >= 0; i--) {
            faded += Math.sqrt(q(pull, i, turn)) * h[i];
            if (faded > FADED) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Follows f = u/\u221ar and its slope in the logarithm of r outward.
     *
     * @param pull what it feels, with or without the potential
     * @param f    if not null, gets the values
     * @param last gets f, its slope and the number of zeros on the way
     */
    private void follow(double[] pull, int l, double[] f, double[] g, double[] last) {
        double turn = (l + 0.5) * (l + 0.5);
        int from = start(pull, turn);
        double a = 1e-100;
        double b = Math.sqrt(from == 0 ? turn : Math.max(0, q(pull, from, turn))) * a;
        int zeros = 0;
        if (f != null) {
            f[from] = a;
            g[from] = b;
        }
        for (int i = from; i < h.length; i++) {
            double q1 = turn + pull[2 * i];
            double q2 = turn + pull[2 * i + 1];
            double step = h[i];
            double skew = Math.sqrt(3) / 12 * step * step * (q1 - q2);
            double c = 0.5 * step * (q1 + q2);
            double s = skew * skew + step * c;
            double even;
            double odd;
            if (Math.abs(s) < 0.05) {
                even = 1 + s / 2 * (1 + s / 12 * (1 + s / 30 * (1 + s / 56 * (1 + s / 90))));
                odd = 1 + s / 6 * (1 + s / 20 * (1 + s / 42 * (1 + s / 72 * (1 + s / 110))));
            } else if (s > 0) {
                double root = Math.sqrt(s);
                even = Math.cosh(root);
                odd = Math.sinh(root) / root;
            } else {
                double root = Math.sqrt(-s);
                even = Math.cos(root);
                odd = Math.sin(root) / root;
            }
            double next = (even + skew * odd) * a + step * odd * b;
            b = c * odd * a + (even - skew * odd) * b;
            if (next < 0 != a < 0) {
                zeros++;
            }
            a = next;
            if (f != null) {
                f[i + 1] = a;
                g[i + 1] = b;
            }
            if (Math.abs(a) + Math.abs(b) > 1e150) {
                a *= 1e-150;
                b *= 1e-150;
                if (f != null) {
                    for (int j = from; j <= i + 1; j++) {
                        f[j] *= 1e-150;
                        g[j] *= 1e-150;
                    }
                }
            }
        }
        last[0] = a;
        last[1] = b;
        last[2] = zeros;
    }

    /** How large the wave is far out, from its end. */
    private double size(int l, double[] last, Bessel free) {
        double end = r[r.length - 1];
        double u = Math.sqrt(end) * last[0];
        double slope = (0.5 * last[0] + last[1]) / Math.sqrt(end) / k;
        if (isCoulomb()) {
            double x = k * end;
            double square = 1 - 2 * eta / x - l * (l + 1) / (x * x);
            // The size still changes a little with the speed, which is part of the slope.
            slope += u * (2 * eta / (x * x) + 2.0 * l * (l + 1) / (x * x * x)) / (4 * square);
            return Math.pow(square, 0.25) * Math.hypot(u, slope / Math.sqrt(square));
        }
        return Math.hypot(slope * free.cosine[l] - u * free.cosineSlope(l), u * free.sineSlope(l) - slope * free.sine[l]);
    }

    /** The shift in phase at the end of a wave, up to a multiple of 2\u03c0. */
    private double shift(int l, double[] last, Bessel free) {
        double end = r[r.length - 1];
        double u = Math.sqrt(end) * last[0];
        double slope = (0.5 * last[0] + last[1]) / Math.sqrt(end) / k;
        return Math.atan2(u * free.sineSlope(l) - slope * free.sine[l],
                slope * free.cosine[l] - u * free.cosineSlope(l));
    }

    private double[] shifts() {
        double x = k * r[r.length - 1];
        Bessel free = new Bessel(x, MOST_L);
        double[] found = new double[MOST_L + 1];
        double[] last = new double[3];
        int quiet = 0;
        for (int l = 0; l <= MOST_L; l++) {
            if (free.cosine[l] >= Bessel.HUGE) {
                return Arrays.copyOf(found, Math.max(l, Radial.MOST_L + 1));
            }
            // Steps make a small error of their own, which is nearly the same without the potential. It has to go, or
            // it would add up over all the waves straight ahead.
            follow(bare, l, null, null, last);
            double error = shift(l, last, free);
            follow(pull, l, null, null, last);
            double shift = shift(l, last, free);
            // The angle of the free wave, and with the shift it has to agree with the zeros counted.
            double angle = Math.atan2(free.sine[l], free.cosine[l]);
            angle += 2 * Math.PI * Math.rint((Bessel.turned(l, x) - angle) / (2 * Math.PI));
            shift += 2 * Math.PI * Math.rint(((last[2] + 0.5) * Math.PI - angle - shift) / (2 * Math.PI));
            shift -= Math.atan(Math.tan(error));
            found[l] = shift;
            quiet = Math.abs(shift) * (2 * l + 1) < SMALL ? quiet + 1 : 0;
            if (quiet > 2 && l > k * potential.range() && l >= Radial.MOST_L) {
                return Arrays.copyOf(found, l + 1);
            }
        }
        return found;
    }

    private double[] coulombShifts() {
        double[] found = new double[MOST_L + 1];
        // Stirling's formula far up, and then down one at a time.
        int far = 30;
        double re = far + 1;
        double size = Math.log(Math.hypot(re, eta));
        double angle = Math.atan2(eta, re);
        double square = re * re + eta * eta;
        found[0] = (re - 0.5) * angle + eta * size - eta - eta / (12 * square)
                - (eta * eta * eta - 3 * re * re * eta) / (360 * square * square * square);
        for (int n = 1; n <= far; n++) {
            found[0] -= Math.atan(eta / n);
        }
        for (int l = 1; l <= MOST_L; l++) {
            found[l] = found[l - 1] + Math.atan(eta / l);
        }
        return found;
    }

    public Potential potential() {
        return potential;
    }

    public double energy() {
        return energy;
    }

    /** The wave number far out. */
    public double k() {
        return k;
    }

    /** The shift in phase of one angular momentum, in radians. It is zero if it is too small to matter. */
    public double shift(int l) {
        return l < shifts.length ? shifts[l] : 0;
    }

    /** The highest angular momentum whose shift matters. */
    public int reach() {
        return shifts.length - 1;
    }

    /** Whether the total cross section is a number. That of a Coulomb potential is not. */
    public boolean hasTotal() {
        return !isCoulomb();
    }

    /** The part of the total cross section that one angular momentum gives. */
    public double part(int l) {
        double sine = Math.sin(shift(l));
        return 4 * Math.PI / (k * k) * (2 * l + 1) * sine * sine;
    }

    public double total() {
        if (!hasTotal()) {
            return Double.POSITIVE_INFINITY;
        }
        double total = 0;
        for (int l = shifts.length - 1; l >= 0; l--) {
            total += part(l);
        }
        return total;
    }

    /** The amplitude of the wave scattered through an angle, as a real and an imaginary part. */
    public double[] amplitude(double angle) {
        if (isCoulomb()) {
            double s = Math.sin(angle / 2);
            double phase = 2 * shifts[0] - 2 * eta * Math.log(s);
            double size = -eta / (2 * k * s * s);
            return new double[] { size * Math.cos(phase), size * Math.sin(phase) };
        }
        double c = Math.cos(angle);
        double before = 0;
        double now = 1;
        double re = 0;
        double im = 0;
        for (int l = 0; l < shifts.length; l++) {
            double sine = Math.sin(shifts[l]);
            re += (2 * l + 1) * now * sine * Math.cos(shifts[l]);
            im += (2 * l + 1) * now * sine * sine;
            double next = ((2 * l + 1) * c * now - l * before) / (l + 1);
            before = now;
            now = next;
        }
        return new double[] { re / k, im / k };
    }

    /** The cross section for each unit of solid angle. */
    public double differential(double angle) {
        double[] f = amplitude(angle);
        return f[0] * f[0] + f[1] * f[1];
    }

    /** The same in the Born approximation, which takes the potential to be weak. */
    public double born(double angle) {
        double f = bornAmplitude(2 * k * Math.sin(angle / 2));
        return f * f;
    }

    private double bornAmplitude(double kick) {
        double kinetic = potential.kinetic();
        double depth = potential.values().get(0);
        switch (potential.kind()) {
        case COULOMB -> {
            return -strength() / kinetic / (kick * kick);
        }
        case SCREENED -> {
            double range = potential.range();
            return -strength() / kinetic / (kick * kick + 1 / (range * range));
        }
        case WELL -> {
            double size = potential.size();
            double x = kick * size;
            double shape = x < 1e-2 ? 1.0 / 3 - x * x / 30 : (Math.sin(x) - x * Math.cos(x)) / (x * x * x);
            return depth / kinetic * size * size * size * shape;
        }
        default -> {
            double end = potential.size() + 40 * potential.values().get(2);
            int n = 1200;
            double sum = 0;
            for (int i = 1; i <= n; i++) {
                double at = end * i / n;
                double x = kick * at;
                double wave = x < 1e-4 ? 1 - x * x / 6 : Math.sin(x) / x;
                sum += (i == n ? 1 : i % 2 == 1 ? 4 : 2) * at * at * potential.at(at) * wave;
            }
            return -sum * end / n / 3 / kinetic;
        }
        }
    }

    /**
     * What the potential looks like to a very slow particle: the radius of the hard ball that would do the same. It is
     * less than zero for a weak pull, and jumps from one infinity to the other when a new level is bound.
     */
    public static double length(Potential v) {
        double slow = 1e-4 / v.range();
        Scattering s = new Scattering(v, v.kinetic() * slow * slow);
        return s.hasTotal() ? -Math.tan(s.shift(0)) / slow : Double.NaN;
    }

    /** The radial wave of one angular momentum, scaled so that far out it is a sine that goes from \u22121 to 1. */
    public PartialWave partial(int l) {
        double[] f = new double[r.length];
        double[] g = new double[r.length];
        double[] last = new double[3];
        follow(pull, l, f, g, last);
        Bessel free = isCoulomb() ? null : new Bessel(k * r[r.length - 1], l);
        if (free != null && free.cosine[l] >= Bessel.HUGE) {
            // The barrier keeps it so far away that it never meets the potential.
            return new PartialWave(this, l, null, null, null, null);
        }
        double scale = 1 / size(l, last, free);
        for (int i = 0; i < f.length; i++) {
            f[i] *= scale;
            g[i] *= scale;
        }
        return new PartialWave(this, l, r, h, f, g);
    }
}
