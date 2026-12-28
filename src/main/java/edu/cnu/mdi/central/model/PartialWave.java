package edu.cnu.mdi.central.model;

import java.util.Arrays;

/** The radial wave of a beam for one angular momentum. Far out it is a sine that goes from \u22121 to 1. */
public final class PartialWave implements Wave {

    private final Scattering scattering;
    private final int l;
    /** Null if this is the same as without the potential. */
    private final double[] r;
    private final double[] h;
    private final double[] f;
    private final double[] g;

    PartialWave(Scattering scattering, int l, double[] r, double[] h, double[] f, double[] g) {
        this.scattering = scattering;
        this.l = l;
        this.r = r;
        this.h = h;
        this.f = f;
        this.g = g;
    }

    @Override
    public int l() {
        return l;
    }

    @Override
    public double energy() {
        return scattering.energy();
    }

    @Override
    public boolean isBound() {
        return false;
    }

    @Override
    public Potential potential() {
        return scattering.potential();
    }

    /** The shift in phase. */
    public double shift() {
        return scattering.shift(l);
    }

    @Override
    public double u(double at) {
        if (at <= 0) {
            return 0;
        }
        if (r == null || at >= r[r.length - 1] && scattering.hasTotal()) {
            return outside(new Bessel(scattering.k() * at, l));
        }
        return inside(at);
    }

    /** The same, given the free waves at that place, or null inside. */
    double u(double at, Bessel free) {
        return r == null || at >= r[r.length - 1] ? outside(free) : inside(at);
    }

    private double outside(Bessel free) {
        double shift = shift();
        // A tiny shift must not be multiplied by a number that was cut off.
        return Math.cos(shift) * free.sine[l] + (Math.abs(shift) < 1e-13 ? 0 : Math.sin(shift) * free.cosine[l]);
    }

    private double inside(double at) {
        if (at <= r[0]) {
            return Math.sqrt(at) * f[0] * Math.pow(at / r[0], l + 0.5);
        }
        int i = Arrays.binarySearch(r, at);
        if (i >= 0) {
            return Math.sqrt(at) * f[i];
        }
        i = -i - 2;
        if (i >= h.length) {
            // Only a Coulomb wave ends anywhere.
            return Double.NaN;
        }
        double t = Math.log(at / r[i]) / h[i];
        double s = 1 - t;
        return Math.sqrt(at) * (s * s * (1 + 2 * t) * f[i] + t * t * (1 + 2 * s) * f[i + 1]
                + h[i] * t * s * (s * g[i] - t * g[i + 1]));
    }

    /** What u would be without the potential. */
    public double free(double at) {
        return at <= 0 ? 0 : new Bessel(scattering.k() * at, l).sine[l];
    }

    @Override
    public double value(double at) {
        double close = Math.max(at, 1e-8 * potential().size());
        return u(close) / close;
    }

    @Override
    public double turningPoint() {
        return Double.POSITIVE_INFINITY;
    }
}
