package edu.cnu.mdi.central.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

/** Phase shifts and cross sections against exact results and a separate method. */
class ScatteringTest {

    private static Potential of(Kind kind, Double... values) {
        return new Potential(Units.NATURAL, 1, kind, List.of(values));
    }

    /** How far apart two angles are if multiples of pi do not count. */
    private static double apart(double a, double b) {
        return Math.abs(Math.sin(a - b));
    }

    private static double[] waves(int l, double x) {
        Bessel b = new Bessel(x, l);
        return new double[] { b.sine[l], b.cosine[l], b.sineSlope(l), b.cosineSlope(l) };
    }

    @Test
    void freeWaves() {
        for (double x : new double[] { 1e-3, 0.4, 1, Math.PI, 4.4934094579, 10, 75, 300 }) {
            Bessel b = new Bessel(x, 40);
            assertEquals(Math.sin(x), b.sine[0], 1e-12);
            // The usual form of l = 2 loses its figures close to the center.
            if (x > 0.3) {
                assertEquals((3 / (x * x) - 1) * Math.sin(x) - 3 / x * Math.cos(x), b.sine[2], 1e-11);
            }
            for (int l = 0; l <= 40; l++) {
                if (b.cosine[l] < Bessel.HUGE) {
                    assertEquals(1, b.sineSlope(l) * b.cosine[l] - b.sine[l] * b.cosineSlope(l), 1e-9, x + " " + l);
                }
            }
        }
    }

    @Test
    void squareWellIsExact() {
        double worst = 0;
        for (double depth : new double[] { 25, 3, -10, -400 }) {
            for (double energy : new double[] { 1e-3, 0.7, 12, 150 }) {
                Scattering s = new Scattering(of(Kind.WELL, depth, 1.0), energy);
                if (energy + depth < 0) {
                    continue;
                }
                double k = s.k();
                double in = Math.sqrt(2 * (energy + depth));
                for (int l = 0; l <= 8; l++) {
                    double[] a = waves(l, in);
                    double[] b = waves(l, k);
                    double exact = Math.atan2(k * b[2] * a[0] - in * a[2] * b[0], in * a[2] * b[1] - k * b[3] * a[0]);
                    worst = Math.max(worst, apart(exact, s.shift(l)));
                }
            }
        }
        System.out.println("Largest difference from the exact square well: " + worst);
        assertTrue(worst < 5e-7, "" + worst);
    }

    /** A hill so high that nothing gets in is a hard ball. */
    @Test
    void hardBall() {
        Potential hill = of(Kind.WELL, -1e5, 1.0);
        double skin = 1 / Math.sqrt(2e5);
        for (double k : new double[] { 0.01, 1, 5 }) {
            Scattering s = new Scattering(hill, k * k / 2);
            // The wave gets in as far as the skin.
            assertEquals(-k * (1 - skin), s.shift(0), 1e-4 * k);
            double[] b = waves(3, k * (1 - skin));
            assertTrue(apart(-Math.atan2(b[0], b[1]), s.shift(3)) < 1e-4 * k);
        }
        assertEquals(4 * Math.PI, new Scattering(hill, 5e-7).total(), 0.1);
        // At high energy it is twice the area, because of the shadow.
        double fast = new Scattering(hill, Scattering.mostEnergy(hill)).total() / Math.PI;
        assertTrue(fast > 2 && fast < 2.25, "" + fast);
        assertEquals(Math.PI, hill.classicalCrossSection(), 1e-12);
    }

    /** Only an edge gives a classical particle an area to hit. */
    @Test
    void classicalCrossSection() {
        assertEquals(4 * Math.PI, of(Kind.WELL, 3.0, 2.0).classicalCrossSection(), 1e-12);
        for (Kind kind : Kind.in(Units.NATURAL)) {
            Potential v = new Potential(Units.NATURAL, 1, kind, kind.usual(Units.NATURAL));
            assertEquals(kind != Kind.WELL, Double.isNaN(v.classicalCrossSection()), kind.toString());
        }
    }

    /** At zero energy the shift is pi for every bound state, and it is small at high energy. */
    @Test
    void shiftsCountTheLevels() {
        for (Potential v : List.of(of(Kind.WELL, 25.0, 1.0), of(Kind.WOODS_SAXON, 50.0, 1.5, 0.15),
                of(Kind.SCREENED, 1.0, 10.0), Potential.usual(Units.NUCLEAR, Kind.WOODS_SAXON))) {
            Radial r = new Radial(v);
            Scattering slow = new Scattering(v, 1e-7 * Scattering.usualEnergy(v));
            for (int l = 0; l <= Radial.MOST_L; l++) {
                assertEquals(r.levels(l, 20).size() * Math.PI, slow.shift(l), 0.05, v + " " + l);
            }
        }
        Potential weak = of(Kind.WELL, 25.0, 1.0);
        assertTrue(new Scattering(weak, Scattering.mostEnergy(weak)).shift(0) < 0.7);
    }

    @Test
    void crossSectionsAddUp() {
        for (Potential v : List.of(of(Kind.WELL, 25.0, 1.0), of(Kind.WELL, -30.0, 1.0),
                of(Kind.SCREENED, 1.0, 2.0), Potential.usual(Units.NUCLEAR, Kind.WOODS_SAXON))) {
            for (double share : new double[] { 1e-3, 0.2, 1 }) {
                Scattering s = new Scattering(v, share * Scattering.usualEnergy(v));
                double total = s.total();
                // The optical theorem.
                assertEquals(1, 4 * Math.PI / s.k() * s.amplitude(0)[1] / total, 1e-9);
                double sum = 0;
                int n = 2000;
                for (int i = 0; i < n; i++) {
                    double angle = (i + 0.5) * Math.PI / n;
                    sum += s.differential(angle) * 2 * Math.PI * Math.sin(angle) * Math.PI / n;
                }
                assertEquals(1, sum / total, 1e-4, v + " " + share);
            }
        }
    }

    @Test
    void coulomb() {
        for (double charge : new double[] { 1, -1 }) {
            Potential v = of(Kind.COULOMB, charge);
            // This makes the size of eta 1.
            Scattering s = new Scattering(v, 0.5);
            double eta = -charge;
            assertEquals(-0.3016403204675331 * Math.signum(eta), s.shift(0), 1e-10);
            double exact = 1 / Math.pow(2 * Math.sin(0.5) * Math.sin(0.5), 2);
            assertEquals(exact, s.differential(1), 1e-10);
            assertEquals(exact, s.born(1), 1e-10);
            assertEquals(Double.POSITIVE_INFINITY, s.total());
            double center = Math.sqrt(2 * Math.PI * eta / Math.expm1(2 * Math.PI * eta));
            assertEquals(1, s.partial(0).value(0) / center, 1e-5);
            // Far out it is a sine with the phase that the exact shift and the logarithm give.
            double r = 60;
            for (int l = 0; l < 3; l++) {
                double phase = r - eta * Math.log(2 * r) - l * Math.PI / 2 + s.shift(l);
                assertEquals(Math.sin(phase), s.partial(l).u(r), 0.06);
            }
        }
        // Screening changes little away from straight ahead, once the energy is well above that of two charges a
        // range apart.
        double screened = new Scattering(of(Kind.SCREENED, 1.0, 2.0), 25).differential(2);
        double bare = new Scattering(of(Kind.COULOMB, 1.0), 25).differential(2);
        assertEquals(1, screened / bare, 0.05);
    }

    @Test
    void bornIsRightForWeakPotentials() {
        for (Potential v : List.of(of(Kind.WELL, 0.01, 1.0), of(Kind.SCREENED, 0.001, 1.0),
                of(Kind.WOODS_SAXON, -0.01, 1.0, 0.1))) {
            Scattering s = new Scattering(v, 8);
            for (double angle : new double[] { 0, 0.3, 1 }) {
                assertEquals(1, s.differential(angle) / s.born(angle), 0.02, v + " " + angle);
            }
        }
    }

    @Test
    void scatteringLength() {
        for (double depth : new double[] { 0.5, 3, 10, -5 }) {
            double x = Math.sqrt(2 * Math.abs(depth));
            double exact = 1 - (depth > 0 ? Math.tan(x) : Math.tanh(x)) / x;
            assertEquals(exact, Scattering.length(of(Kind.WELL, depth, 1.0)), 1e-5 * Math.abs(exact));
        }
    }

    /** Numerov's method on an even grid in r, which shares nothing with the solver. */
    private static double numerov(Potential v, double energy, int l) {
        double k = Math.sqrt(energy / v.kinetic());
        double end = v.kind() == Kind.SCREENED ? 26 * v.range() : v.size() + 28 * v.values().get(2);
        int n = 60000;
        double h = end / n;
        double before = 0;
        double now = Math.pow(h, l + 1);
        double oldW = 0;
        double w = 0;
        double[] u = new double[3];
        for (int i = 1; i <= n + 1; i++) {
            double r = i * h;
            double q = ((v.at(r) - energy) / v.kinetic() + l * (l + 1) / (r * r)) * h * h / 12;
            if (i == 1) {
                // Next to the center l = 1 has a part that is not zero there, and a Coulomb pull has too.
                oldW = l == 1 ? -now / 6 * 1 : v.kind() == Kind.SCREENED && l == 0
                        ? v.at(1e-9) * 1e-9 / v.kinetic() * h / 12 * now * -1 : 0;
                w = now * (1 - q);
            }
            u[0] = u[1];
            u[1] = u[2];
            u[2] = now;
            double next = 2 * w - oldW + 12 * q * now;
            oldW = w;
            w = next;
            double r2 = r + h;
            double q2 = ((v.at(r2) - energy) / v.kinetic() + l * (l + 1) / (r2 * r2)) * h * h / 12;
            before = now;
            now = next / (1 - q2);
            if (Math.abs(now) > 1e100) {
                now *= 1e-100;
                w *= 1e-100;
                oldW *= 1e-100;
                u[1] *= 1e-100;
                u[2] *= 1e-100;
            }
        }
        // The ends of the last two steps against the free waves.
        double[] a = waves(l, k * (n - 1) * h);
        double[] b = waves(l, k * (n + 1) * h);
        return Math.atan2(u[0] * b[0] - u[2] * a[0], u[2] * a[1] - u[0] * b[1]);
    }

    @Test
    void agreesWithAnotherMethod() {
        Random random = new Random(5);
        double worst = 0;
        for (int i = 0; i < 12; i++) {
            double sign = i % 4 == 3 ? -1 : 1;
            Potential v = i % 2 == 0 ? of(Kind.WOODS_SAXON, sign * 20 * random.nextDouble() + 1, 1.0,
                    0.05 + 0.2 * random.nextDouble())
                    : of(Kind.SCREENED, sign * (0.5 + 2 * random.nextDouble()), 0.5 + random.nextDouble());
            double energy = Scattering.usualEnergy(v) * (0.01 + random.nextDouble());
            Scattering s = new Scattering(v, energy);
            for (int l : new int[] { 0, 2, 4 }) {
                double off = apart(numerov(v, energy, l), s.shift(l));
                worst = Math.max(worst, off);
                assertTrue(off < 1e-5, v + " " + energy + " l=" + l + ": " + off);
            }
        }
        System.out.println("Largest difference from Numerov: " + worst);
    }

    @Test
    void wavesMatchTheirShifts() {
        for (Potential v : List.of(of(Kind.WELL, 25.0, 1.0), of(Kind.SCREENED, -1.0, 2.0),
                Potential.usual(Units.NUCLEAR, Kind.WOODS_SAXON))) {
            Scattering s = new Scattering(v, 0.5 * Scattering.usualEnergy(v));
            for (int l = 0; l < s.reach(); l += 3) {
                PartialWave w = s.partial(l);
                Bessel far = new Bessel(s.k() * 60 * v.range(), l);
                double r = far.x / s.k();
                assertEquals(Math.cos(s.shift(l)) * far.sine[l] + Math.sin(s.shift(l)) * far.cosine[l], w.u(r), 1e-9);
                // The equation itself, by differences.
                double at = 0.7 * v.size();
                double h = 1e-3 * v.size();
                double bend = (w.u(at + h) - 2 * w.u(at) + w.u(at - h)) / (h * h);
                double should = (v.effective(l, at) - s.energy()) / v.kinetic() * w.u(at);
                assertEquals(should, bend, 1e-3 * s.k() * s.k() + 1e-3 * Math.abs(should), v + " " + l);
            }
        }
    }

    @Test
    void refusesWhatCannotScatter() {
        assertThrows(IllegalArgumentException.class, () -> new Scattering(of(Kind.BOX, 1.0), 1));
        assertThrows(IllegalArgumentException.class, () -> new Scattering(of(Kind.WELL, 1.0, 1.0), -1));
        assertThrows(IllegalArgumentException.class, () -> of(Kind.WELL, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> of(Kind.WELL, 1.0, -1.0));
        assertTrue(new Radial(of(Kind.COULOMB, -1.0)).levels().isEmpty());
        assertTrue(new Radial(of(Kind.WELL, -20.0, 1.0)).levels().isEmpty());
    }

    /** One energy must not take long, even for the kinds that need the most waves. */
    @Test
    void isQuick() {
        for (Units units : Units.values()) {
            for (Kind kind : Kind.in(units)) {
                Potential v = Potential.usual(units, kind);
                if (!v.scatters()) {
                    continue;
                }
                double top = Scattering.mostEnergy(v);
                new Scattering(v, top);
                long start = System.nanoTime();
                Scattering s = new Scattering(v, top);
                double ms = (System.nanoTime() - start) / 1e6;
                System.out.printf("%s %s: %.4g, up to l = %d, %.1f ms%n", units, kind, top, s.reach(), ms);
                assertTrue(ms < 400);
            }
        }
    }

    /** The picture has to agree with the amplitude far out, and obey the equation. */
    @Test
    void pictureOfTheBeam() {
        for (Potential v : List.of(of(Kind.WELL, 25.0, 1.0), of(Kind.COULOMB, -1.0))) {
            Scattering s = new Scattering(v, 8);
            int n = 400;
            Beam beam = Beam.of(s, n);
            double h = 2 * beam.size() / n;
            // In spherical coordinates the wave has no change around z, so there is one more term with a slope.
            int j = n / 2 + (int) (2.2 / h);
            int i = n / 2 + (int) (1.3 / h);
            int at = i + n * j;
            double up = beam.size() * ((2 * j + 1.0) / n - 1);
            double z = beam.size() * ((2 * i + 1.0) / n - 1);
            float[] f = beam.re();
            double bend = (f[at + 1] + f[at - 1] + f[at + n] + f[at - n] - 4 * f[at]) / (h * h)
                    + (f[at + n] - f[at - n]) / (2 * h * up);
            double should = 2 * (v.at(Math.hypot(up, z)) - 8) * f[at];
            assertEquals(should, bend, 0.06 * 16, v.toString());
            if (s.hasTotal()) {
                double r = Math.hypot(up, z);
                double[] a = s.amplitude(Math.atan2(up, z));
                // The next term is smaller by about l(l + 1)/2kr.
                assertEquals(Math.hypot(a[0], a[1]) / r, Math.hypot(beam.reOut()[at], beam.imOut()[at]), 0.3 / r);
            }
        }
    }
}
