package edu.cnu.mdi.central.model;

import java.util.stream.IntStream;

/**
 * The wave of a beam that comes from the left along z and meets a potential, in a plane through the center.
 *
 * <p>The beam alone has size 1. Values go along z first and then up.
 *
 * @param n         the number of points each way
 * @param size      how far the plane reaches from the center
 * @param re        the real part of the whole wave
 * @param im        its imaginary part
 * @param reOut     the real part of the scattered wave, or null if there is no telling it apart
 * @param imOut     its imaginary part
 */
public record Beam(int n, double size, float[] re, float[] im, float[] reOut, float[] imOut) {

    /** A size that shows both the potential and the waves. */
    public static double usualSize(Scattering s) {
        double wave = 2 * Math.PI / s.k();
        return s.hasTotal() ? 2.5 * s.potential().range() + 1.5 * wave : s.coulombView() / s.k();
    }

    /** Works out the wave with an even number of points each way. */
    public static Beam of(Scattering s, int n) {
        double size = usualSize(s);
        double k = s.k();
        double far = size * Math.sqrt(2);
        boolean apart = s.hasTotal();
        int most = apart ? s.reach() : Math.min(Scattering.MOST_L, (int) (k * far) + 25);
        // Close enough together for straight lines between them, also where the potential makes the waves shorter.
        double deep = s.potential().kind() == Kind.SCREENED || !apart ? 4 * s.energy()
                : Math.max(0, s.potential().values().get(0));
        double fast = Math.sqrt((s.energy() + deep) / s.potential().kinetic());
        int places = (int) Math.max(600, Math.min(4000, far * fast / 0.05));
        double gap = far / (places - 1);
        PartialWave[] waves = IntStream.rangeClosed(0, most).parallel().mapToObj(s::partial).toArray(PartialWave[]::new);
        // For each distance, what each l gives before its Legendre polynomial.
        double[][] parts = IntStream.range(0, places).parallel().mapToObj(i -> {
            double r = Math.max(i * gap, 1e-6 * gap);
            double x = k * r;
            Bessel free = apart ? new Bessel(x, most) : null;
            double[] row = new double[2 * most + 2];
            for (int l = 0; l <= most; l++) {
                double u = apart ? waves[l].u(r, free) : waves[l].u(r);
                double shift = s.shift(l);
                double re = u * Math.cos(shift) - (apart ? free.sine[l] : 0);
                double im = u * Math.sin(shift);
                double weight = (2 * l + 1) / x;
                // Times i to the power l.
                boolean turned = l % 2 == 1;
                double sign = l % 4 < 2 ? weight : -weight;
                row[2 * l] = sign * (turned ? -im : re);
                row[2 * l + 1] = sign * (turned ? re : im);
            }
            return row;
        }).toArray(double[][]::new);

        float[] re = new float[n * n];
        float[] im = new float[n * n];
        float[] reOut = apart ? new float[n * n] : null;
        float[] imOut = apart ? new float[n * n] : null;
        // The lower half is the same as the upper half.
        IntStream.range(n / 2, n).parallel().forEach(j -> {
            double up = size * ((2 * j + 1.0) / n - 1);
            for (int i = 0; i < n; i++) {
                double z = size * ((2 * i + 1.0) / n - 1);
                double r = Math.hypot(up, z);
                double place = r / gap;
                int at = Math.min(places - 2, (int) place);
                double t = place - at;
                double[] a = parts[at];
                double[] b = parts[at + 1];
                double c = z / r;
                double before = 0;
                double now = 1;
                double sumRe = 0;
                double sumIm = 0;
                for (int l = 0; l <= most; l++) {
                    sumRe += now * (a[2 * l] + t * (b[2 * l] - a[2 * l]));
                    sumIm += now * (a[2 * l + 1] + t * (b[2 * l + 1] - a[2 * l + 1]));
                    double next = ((2 * l + 1) * c * now - l * before) / (l + 1);
                    before = now;
                    now = next;
                }
                for (int here : new int[] { i + n * j, i + n * (n - 1 - j) }) {
                    if (apart) {
                        reOut[here] = (float) sumRe;
                        imOut[here] = (float) sumIm;
                    }
                    re[here] = (float) (sumRe + (apart ? Math.cos(k * z) : 0));
                    im[here] = (float) (sumIm + (apart ? Math.sin(k * z) : 0));
                }
            }
        });
        return new Beam(n, size, re, im, reOut, imOut);
    }
}
