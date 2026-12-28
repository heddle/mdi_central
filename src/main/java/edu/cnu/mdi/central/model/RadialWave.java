package edu.cnu.mdi.central.model;

/** The radial part of a wavefunction, either a bound state or a trial that may run away. */
public final class RadialWave implements Wave {

    /**
     * What measurements give on average.
     *
     * @param potential   the potential energy
     * @param radial      the kinetic energy of moving in and out
     * @param around      the kinetic energy of going around
     * @param r           the distance from the center
     * @param rms         the square root of the average of r\u00b2
     * @param spread      the uncertainty of r
     * @param inverse     the average of 1/r
     * @param forbidden   the chance of being where the energy is below the effective potential
     * @param center      the chance per volume of being at the center
     */
    public record Averages(double potential, double radial, double around, double r, double rms, double spread,
            double inverse, double forbidden, double center) {
    }

    private final Radial radial;
    private final int l;
    private final int twoJ;
    private final double energy;
    private final double[] f;
    private final double[] g;
    private final boolean bound;
    private Averages averages;

    RadialWave(Radial radial, int l, int twoJ, double energy, double[] f, double[] g, boolean bound) {
        this.radial = radial;
        this.l = l;
        this.twoJ = twoJ;
        this.energy = energy;
        this.f = f;
        this.g = g;
        this.bound = bound;
        double size = bound ? 1 / Math.sqrt(sum(r -> 1)) : 1 / inside();
        for (int i = 0; i < f.length; i++) {
            f[i] *= size;
            g[i] *= size;
        }
    }

    /** The largest u within the outermost turning point, which is what a trial is scaled by. */
    private double inside() {
        double most = 0;
        double all = 0;
        for (int i = 0; i < f.length; i++) {
            double u = Math.abs(Math.sqrt(radial.r[i]) * f[i]);
            if (energy > radial.potential().effective(l, twoJ, radial.r[i] * (1 - 1e-9))) {
                most = Math.max(most, u);
            }
            all = Math.max(all, u);
        }
        return most > 0 ? most : all;
    }

    private interface Weight {
        double at(double r);
    }

    /** Adds up u\u00b2 times a weight, right to fourth order. The weight may jump at the end of a step. */
    private double sum(Weight weight) {
        double total = 0;
        for (int i = 0; i < f.length - 1; i++) {
            for (int side = 0; side < 2; side++) {
                double t = 0.5 + (side == 0 ? -1 : 1) * Math.sqrt(3) / 6;
                double r = radial.inner[2 * i + side];
                double value = between(i, t);
                double u2 = r * value * value;
                // Because dr = r dx.
                total += 0.5 * Radial.H * r * u2 * weight.at(r);
            }
        }
        return total;
    }

    /** The function f part of the way along a step, from its values and slopes at the ends. */
    private double between(int i, double t) {
        double s = 1 - t;
        return s * s * (1 + 2 * t) * f[i] + t * t * (1 + 2 * s) * f[i + 1]
                + Radial.H * t * s * (s * g[i] - t * g[i + 1]);
    }

    @Override
    public int l() {
        return l;
    }

    @Override
    public double energy() {
        return energy;
    }

    @Override
    public boolean isBound() {
        return bound;
    }

    @Override
    public Potential potential() {
        return radial.potential();
    }

    /** How far out the wave was followed. Beyond this a bound state is as good as zero. */
    public double reach() {
        return radial.r[f.length - 1];
    }

    /** The function u = rR. For a bound state its square is the chance per length of being at that distance. */
    @Override
    public double u(double r) {
        if (r <= 0) {
            return 0;
        }
        return Math.sqrt(r) * f(r);
    }

    private double f(double r) {
        double place = Math.log(r / radial.r[0]) / Radial.H;
        if (place <= 0) {
            return f[0] * Math.exp((l + 0.5) * place * Radial.H);
        }
        int i = (int) place;
        if (i >= f.length - 1) {
            return place < f.length - 1 + 1e-6 ? f[f.length - 1] : bound ? 0 : Double.NaN;
        }
        return between(i, place - i);
    }

    /** The radial wavefunction R = u/r. */
    @Override
    public double value(double r) {
        double close = Math.max(r, radial.r[0]);
        return f(close) / Math.sqrt(close);
    }

    /** The distance within which the particle is found with the given chance. */
    public double within(double chance) {
        double total = 0;
        for (int i = 0; i < f.length - 1; i++) {
            double part = 0;
            for (int side = 0; side < 2; side++) {
                double t = 0.5 + (side == 0 ? -1 : 1) * Math.sqrt(3) / 6;
                double r = radial.inner[2 * i + side];
                double value = between(i, t);
                part += 0.5 * Radial.H * r * r * value * value;
            }
            if (total + part >= chance) {
                return radial.r[i] + (chance - total) / part * (radial.r[i + 1] - radial.r[i]);
            }
            total += part;
        }
        return reach();
    }

    /** The distance where the particle is most likely to be found: the highest point of u\u00b2. */
    public double mostLikely() {
        int best = 1;
        double most = 0;
        for (int i = 1; i < f.length - 1; i++) {
            double u2 = radial.r[i] * f[i] * f[i];
            if (u2 > most) {
                most = u2;
                best = i;
            }
        }
        // The slope of u, times r / sqrt(r), changes sign on one side or the other.
        int low = f[best] * (0.5 * f[best] + g[best]) > 0 ? best : best - 1;
        double a = Math.abs(0.5 * f[low] + g[low]);
        double b = Math.abs(0.5 * f[low + 1] + g[low + 1]);
        return radial.r[low] * Math.exp(Radial.H * a / (a + b));
    }

    /** The outermost distance where the energy is above the effective potential, or 0 if there is none. */
    @Override
    public double turningPoint() {
        for (int i = f.length - 1; i > 0; i--) {
            if (energy > potential().effective(l, twoJ, radial.r[i] * (1 - 1e-9))) {
                return radial.r[i];
            }
        }
        return 0;
    }

    /** The averages in a bound state. */
    public Averages averages() {
        if (!bound) {
            throw new IllegalStateException("Only a bound state has averages.");
        }
        if (averages == null) {
            Potential v = potential();
            double potential = sum(r -> v.at(r) + Potential.turning(l, twoJ) * v.spin(r));
            double around = l == 0 ? 0 : v.kinetic() * l * (l + 1) * sum(r -> 1 / (r * r));
            double mean = sum(r -> r);
            double square = sum(r -> r * r);
            double spread = Math.sqrt(sum(r -> (r - mean) * (r - mean)));
            double center = l == 0 ? value(0) * value(0) / (4 * Math.PI) : 0;
            averages = new Averages(potential, energy - potential - around, around, mean, Math.sqrt(square), spread,
                    sum(r -> 1 / r), sum(r -> energy < v.effective(l, twoJ, r) ? 1 : 0), center);
        }
        return averages;
    }

}
