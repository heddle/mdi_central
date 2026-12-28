package edu.cnu.mdi.central.model;

/** A spherical harmonic: how a state with angular momentum depends on direction. */
public final class Harmonic {

    private static final String[][] NAMES = { { "s" }, { "py", "pz", "px" },
            { "dxy", "dyz", "dz\u00b2", "dxz", "dx\u00b2\u2212y\u00b2" } };

    private final int l;
    private final int m;
    private final int size;
    private final boolean lobes;
    private final double scale;

    /**
     * @param l     the angular momentum
     * @param m     from -l to l. For lobes, m above 0 goes as cos(m phi) and m below 0 as sin(|m| phi).
     * @param lobes true for the real kind with lobes, false for the kind with a definite m
     */
    public Harmonic(int l, int m, boolean lobes) {
        if (l < 0 || Math.abs(m) > l) {
            throw new IllegalArgumentException("There is no such harmonic.");
        }
        this.l = l;
        this.m = m;
        this.lobes = lobes;
        size = Math.abs(m);
        double ratio = (2 * l + 1) / (4 * Math.PI);
        for (int i = l - size + 1; i <= l + size; i++) {
            ratio /= i;
        }
        // The usual sign for a definite m above zero, and lobes that start out positive.
        double sign = !lobes && m > 0 && m % 2 != 0 ? -1 : 1;
        scale = sign * Math.sqrt(lobes && m != 0 ? 2 * ratio : ratio);
    }

    /** The name chemists use for the lobes, or one that gives m. */
    public static String name(int l, int m, boolean lobes) {
        if (lobes && l < NAMES.length) {
            return NAMES[l][m + l];
        }
        if (lobes && m != 0) {
            return (m > 0 ? "cos " : "sin ") + (Math.abs(m) == 1 ? "" : Math.abs(m)) + "\u03c6";
        }
        return "m = " + (m > 0 && !lobes ? "+" : "") + String.valueOf(m).replace('-', '\u2212');
    }

    /**
     * Its value in a direction, with its real part first.
     *
     * @param x the direction, as a vector of length 1
     */
    public void at(double x, double y, double z, double[] value) {
        // The Legendre function without its power of sin(theta), which goes into the part below.
        double before = 0;
        double p = 1;
        for (int i = 1; i <= size; i++) {
            p *= 2 * i - 1;
        }
        for (int i = size + 1; i <= l; i++) {
            double next = ((2 * i - 1) * z * p - (i + size - 1) * before) / (i - size);
            before = p;
            p = next;
        }
        // (sin(theta) exp(i phi)) to the power |m|.
        double re = 1;
        double im = 0;
        for (int i = 0; i < size; i++) {
            double next = re * x - im * y;
            im = re * y + im * x;
            re = next;
        }
        if (lobes) {
            value[0] = scale * p * (m < 0 ? im : re);
            value[1] = 0;
        } else {
            value[0] = scale * p * re;
            value[1] = scale * p * (m < 0 ? -im : im);
        }
    }
}
