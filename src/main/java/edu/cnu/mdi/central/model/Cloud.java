package edu.cnu.mdi.central.model;

import java.util.stream.IntStream;

/**
 * A state in three dimensions: one orbital, or an equal mixture of two that changes in time.
 *
 * <p>The wavefunction is (A + B exp(-i phase))/\u221a2 for a mixture. The phase that both share means nothing, so it is
 * left out, and A stands still.
 */
public final class Cloud {

    /** One orbital: a radial wave with a harmonic. */
    private record Part(RadialWave wave, Harmonic harmonic, double scale) {
    }

    private final Part first;
    private final Part second;
    private final double size;

    /** One orbital. */
    public Cloud(RadialWave wave, Harmonic harmonic) {
        first = new Part(wave, harmonic, 1);
        second = null;
        size = size(wave);
    }

    /** An equal mixture of two different orbitals. */
    public Cloud(RadialWave wave, Harmonic harmonic, RadialWave other, Harmonic otherHarmonic) {
        first = new Part(wave, harmonic, Math.sqrt(0.5));
        second = new Part(other, otherHarmonic, Math.sqrt(0.5));
        size = Math.max(size(wave), size(other));
    }

    private static double size(RadialWave wave) {
        return Math.min(1.05 * wave.within(0.998), 1.04 * wave.potential().wall());
    }

    /** Half the side of a cube that holds nearly all of it. */
    public double size() {
        return size;
    }

    public boolean isMixture() {
        return second != null;
    }

    /** How fast the phase turns: the difference between the two energies over h-bar. */
    public double rate() {
        return second == null ? 0
                : (second.wave.energy() - first.wave.energy()) / first.wave.potential().units().hbar();
    }

    /**
     * The values of both parts at many points.
     *
     * @param nx how many points there are across
     * @param ny how many there are up
     * @param nz how many there are deep
     * @param re the real parts of A, and of B if there is one
     * @param im the imaginary parts
     */
    public record Samples(int nx, int ny, int nz, float[][] re, float[][] im) {

        /** The wavefunction at one phase, with its size too. */
        public Moment at(double phase) {
            int n = re[0].length;
            if (re.length == 1) {
                float[] size = new float[n];
                IntStream.range(0, n / nx).parallel().forEach(row -> {
                    for (int i = row * nx; i < (row + 1) * nx; i++) {
                        size[i] = (float) Math.sqrt(re[0][i] * re[0][i] + im[0][i] * im[0][i]);
                    }
                });
                return new Moment(nx, ny, nz, re[0], im[0], size);
            }
            float c = (float) Math.cos(phase);
            float s = (float) Math.sin(phase);
            float[] a = new float[n];
            float[] b = new float[n];
            float[] size = new float[n];
            IntStream.range(0, n / nx).parallel().forEach(row -> {
                for (int i = row * nx; i < (row + 1) * nx; i++) {
                    a[i] = re[0][i] + c * re[1][i] + s * im[1][i];
                    b[i] = im[0][i] + c * im[1][i] - s * re[1][i];
                    size[i] = (float) Math.sqrt(a[i] * a[i] + b[i] * b[i]);
                }
            });
            return new Moment(nx, ny, nz, a, b, size);
        }
    }

    /**
     * The wavefunction at many points at one time.
     *
     * @param re   its real part
     * @param im   its imaginary part
     * @param size its absolute value
     */
    public record Moment(int nx, int ny, int nz, float[] re, float[] im, float[] size) {

        private static final int BINS = 8192;

        /**
         * The absolute value at the surface that holds a share of the total chance, if everywhere inside is higher.
         */
        public float edge(double share) {
            float most = 0;
            for (float v : size) {
                most = Math.max(most, v);
            }
            if (most == 0) {
                return 0;
            }
            // Bins that are even in the absolute value are fine enough at the values that matter.
            double[] held = new double[BINS + 1];
            double total = 0;
            for (float v : size) {
                double chance = (double) v * v;
                held[(int) (v / most * BINS)] += chance;
                total += chance;
            }
            double sum = 0;
            for (int bin = BINS; bin >= 0; bin--) {
                if (sum + held[bin] >= share * total) {
                    double part = held[bin] > 0 ? (share * total - sum) / held[bin] : 0;
                    return (float) (most * (bin + 1 - part) / BINS);
                }
                sum += held[bin];
            }
            return 0;
        }

        /** Whether the absolute value stays below a value everywhere on the outside of the grid. */
        public boolean closed(float edge) {
            for (int k = 0; k < nz; k++) {
                for (int j = 0; j < ny; j++) {
                    boolean side = k == 0 || j == 0 || k == nz - 1 || j == ny - 1;
                    for (int i = 0; i < nx; i += side ? 1 : nx - 1) {
                        if (size[i + nx * (j + ny * k)] > edge) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }
    }

    /** A cube of points around the center, from -size to size each way. */
    public Samples cube(int points) {
        double step = 2 * size / (points - 1);
        return sample(points, points, points,
                (i, j, k, at) -> set(at, -size + i * step, -size + j * step, -size + k * step));
    }

    /** The planes through the center that a slice can be in. */
    public enum Plane {
        XZ("x\u2013z", "x", "z"), YZ("y\u2013z", "y", "z"), XY("x\u2013y", "x", "y");

        private final String title;
        private final String across;
        private final String up;

        Plane(String title, String across, String up) {
            this.title = title;
            this.across = across;
            this.up = up;
        }

        public String across() {
            return across;
        }

        public String up() {
            return up;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    /** A square of points in a plane through the center, from -size to size both ways. */
    public Samples slice(Plane plane, int points) {
        double step = 2 * size / (points - 1);
        return sample(points, points, 1, (i, j, k, at) -> {
            double a = -size + i * step;
            double b = -size + j * step;
            switch (plane) {
            case XZ -> set(at, a, 0, b);
            case YZ -> set(at, 0, a, b);
            case XY -> set(at, a, b, 0);
            }
        });
    }

    private static void set(double[] at, double x, double y, double z) {
        at[0] = x;
        at[1] = y;
        at[2] = z;
    }

    private interface Place {
        void find(int i, int j, int k, double[] at);
    }

    private Samples sample(int nx, int ny, int nz, Place place) {
        Part[] parts = second == null ? new Part[] { first } : new Part[] { first, second };
        float[][] re = new float[parts.length][nx * ny * nz];
        float[][] im = new float[parts.length][nx * ny * nz];
        IntStream.range(0, ny * nz).parallel().forEach(row -> {
            double[] at = new double[3];
            double[] value = new double[2];
            for (int i = 0; i < nx; i++) {
                place.find(i, row % ny, row / ny, at);
                double r = Math.sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]);
                for (int p = 0; p < parts.length; p++) {
                    // At the center itself there is no direction, but only s states are not zero there.
                    double turn = r > 0 ? 1 / r : 0;
                    parts[p].harmonic.at(at[0] * turn, at[1] * turn, at[2] * turn, value);
                    double radial = parts[p].scale * parts[p].wave.value(r);
                    re[p][row * nx + i] = (float) (radial * value[0]);
                    im[p][row * nx + i] = (float) (radial * value[1]);
                }
            }
        });
        return new Samples(nx, ny, nz, re, im);
    }
}
