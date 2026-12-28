package edu.cnu.mdi.central.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class RadialTest {

    private static Potential natural(Kind kind, Double... values) {
        return new Potential(Units.NATURAL, 1, kind, List.of(values));
    }

    private static double energy(List<Level> levels, int l, int nodes) {
        return levels.stream().filter(v -> v.l() == l && v.nodes() == nodes).findFirst().orElseThrow().energy();
    }

    @Test
    void hydrogenLevelsAndDegeneracy() {
        List<Level> levels = new Radial(natural(Kind.COULOMB, 1.0)).levels();
        // Every l from 0 to n - 1, for n up to 7.
        assertEquals(28, levels.size());
        for (Level v : levels) {
            int n = v.nodes() + v.l() + 1;
            assertEquals(-0.5 / (n * n), v.energy(), 1e-8 / (n * n), v.toString());
        }
        assertEquals("1s 2s 2p 3s 3p 3d", String.join(" ",
                levels.subList(0, 6).stream().map(v -> v.name(Units.NATURAL)).toList()));
        assertEquals(-13.6057, new Radial(Potential.usual(Units.ATOMIC, Kind.COULOMB)).levels().get(0).energy(), 1e-4);
    }

    @Test
    void oscillatorLevels() {
        List<Level> levels = new Radial(natural(Kind.OSCILLATOR, 1.0)).levels();
        for (Level v : levels) {
            assertEquals(2 * v.nodes() + v.l() + 1.5, v.energy(), 1e-7, v.toString());
        }
        assertEquals(1 + 1 + 2 + 2 + 3 + 3 + 4, levels.size());
        assertEquals(15, new Radial(Potential.usual(Units.NUCLEAR, Kind.OSCILLATOR)).levels().get(0).energy(), 1e-6);
    }

    @Test
    void boxLevelsAreZerosOfBesselFunctions() {
        List<Level> levels = new Radial(natural(Kind.BOX, 1.0)).levels();
        double[][] zeros = { { Math.PI, 2 * Math.PI, 3 * Math.PI }, { 4.493409457909, 7.725251836938 },
                { 5.763459196895, 9.095011330476 }, { 6.987932000501 } };
        for (int l = 0; l < zeros.length; l++) {
            for (int n = 0; n < zeros[l].length; n++) {
                assertEquals(zeros[l][n] * zeros[l][n] / 2, energy(levels, l, n), 1e-6);
            }
        }
    }

    /** For s states a finite well obeys k cot kR = -K. */
    @Test
    void finiteWell() {
        List<Level> levels = new Radial(natural(Kind.WELL, 25.0, 1.0)).levels();
        int found = 0;
        for (Level v : levels) {
            double k = Math.sqrt(2 * (v.energy() + 25));
            double decay = Math.sqrt(-2 * v.energy());
            if (v.l() == 0) {
                found++;
                assertEquals(0, k * Math.cos(k) + decay * Math.sin(k), 1e-6);
            } else if (v.l() == 1) {
                // The slope of the log of the first spherical Bessel functions, inside and out.
                double inside = k * k * Math.sin(k) / (Math.sin(k) - k * Math.cos(k));
                double outside = -decay * decay / (1 + decay);
                assertEquals(outside, inside, 1e-5);
            }
        }
        // sqrt(50) is between 3 pi/2 and 5 pi/2.
        assertEquals(2, found);
    }

    /** A well binds an s state only if sqrt(2mV)R/h-bar is above pi/2, and then barely. */
    @Test
    void barelyBound() {
        double critical = Math.PI * Math.PI / 8;
        assertTrue(new Radial(natural(Kind.WELL, critical * 0.999, 1.0)).levels().isEmpty());
        List<Level> levels = new Radial(natural(Kind.WELL, critical * 1.001, 1.0)).levels();
        assertEquals(1, levels.size());
        double e = levels.get(0).energy();
        double k = Math.sqrt(2 * (e + critical * 1.001));
        assertEquals(-Math.sqrt(-2 * e), k / Math.tan(k), 1e-8);
        RadialWave.Averages a = new Radial(natural(Kind.WELL, critical * 1.001, 1.0)).state(levels.get(0)).averages();
        assertTrue(a.r() > 100, "far outside the well: " + a.r());
        assertEquals(0.5 / Math.sqrt(-2 * e), a.r(), 0.01 * a.r());
    }

    /** Published for the Yukawa potential with range 10 Bohr radii: 1s -0.407058, 2s -0.049928, 2p -0.046534. */
    @Test
    void screeningSplitsLevels() {
        List<Level> levels = new Radial(natural(Kind.SCREENED, 1.0, 10.0)).levels();
        assertEquals(-0.407058, energy(levels, 0, 0), 1e-6);
        assertEquals(-0.049928, energy(levels, 0, 1), 1e-6);
        assertEquals(-0.046534, energy(levels, 1, 0), 1e-6);
    }

    @Test
    void hydrogenStates() {
        Radial radial = new Radial(natural(Kind.COULOMB, 1.0));
        for (Level v : radial.levels()) {
            RadialWave w = radial.state(v);
            int n = v.nodes() + v.l() + 1;
            int l = v.l();
            RadialWave.Averages a = w.averages();
            String name = v.toString();
            assertEquals(0.5 * (3 * n * n - l * (l + 1)), a.r(), 1e-6 * n * n, name);
            assertEquals(1.0 / (n * n), a.inverse(), 1e-8, name);
            assertEquals(2 * v.energy(), a.potential(), 1e-8, name);
            assertEquals(l * (l + 1) / (n * n * n * (2 * l + 1.0)), a.around(), 1e-8, name);
            assertEquals(Math.sqrt(0.5 * n * n * (5 * n * n + 1 - 3 * l * (l + 1))), a.rms(), 1e-6 * n * n, name);
            assertEquals(l == 0 ? 1 / (Math.PI * n * n * n) : 0, a.center(), 1e-7, name);
        }
        RadialWave s = radial.state(radial.levels().get(0));
        for (double r : new double[] { 0.001, 0.1, 1, 3, 10 }) {
            assertEquals(2 * r * Math.exp(-r), s.u(r), 1e-8);
            assertEquals(2 * Math.exp(-r), s.value(r), 1e-7);
        }
        assertEquals(1 - Math.exp(-4) * 13, 0.7618967, 1e-6);
        assertEquals(2, s.within(0.7618967), 1e-4);
    }

    /** An independent check: a grid that is even in r, with the count of negative pivots. */
    @Test
    void agreesWithAGridForRandomPotentials() {
        Random random = new Random(5);
        for (int run = 0; run < 12; run++) {
            double radius = 1 + random.nextDouble();
            Potential v = natural(Kind.WOODS_SAXON, 10 + 30 * random.nextDouble(), radius,
                    radius * (0.1 + 0.2 * random.nextDouble()));
            Radial radial = new Radial(v);
            for (Level level : radial.levels()) {
                if (level.energy() > -0.5) {
                    continue;
                }
                double near = grid(v, level, 4000);
                double nearer = grid(v, level, 8000);
                double best = (4 * nearer - near) / 3;
                assertEquals(best, level.energy(), 2e-5 * Math.abs(v.values().get(0)), v + " " + level);
            }
        }
    }

    /** Levels that depend on the spin, against the same separate method. */
    @Test
    void spinOrbitAgainstAGrid() {
        Potential v = new Potential(Units.NUCLEAR, 1, Kind.NUCLEUS, List.of(50.0, 4.86, 0.67, 6.0));
        List<Level> levels = new Radial(v).levels();
        levels.parallelStream().filter(level -> level.energy() < -3).forEach(level -> {
            double best = (4 * grid(v, level, 8000) - grid(v, level, 4000)) / 3;
            assertEquals(best, level.energy(), 1e-3, level.toString());
        });
        // More j is lower, and with no spin-orbit force the two agree with Woods-Saxon.
        for (Level a : levels) {
            for (Level b : levels) {
                if (a.l() == b.l() && a.nodes() == b.nodes() && a.twoJ() > b.twoJ()) {
                    assertTrue(a.energy() < b.energy());
                }
            }
        }
        List<Level> none = new Radial(v.with(3, 0)).levels();
        List<Level> plain = new Radial(new Potential(Units.NUCLEAR, 1, Kind.WOODS_SAXON, List.of(50.0, 4.86, 0.67)))
                .levels();
        for (Level a : none) {
            assertEquals(energy(plain, a.l(), a.nodes()), a.energy(), 1e-8);
        }
        assertEquals(plain.stream().mapToInt(Level::room).sum(), none.stream().mapToInt(Level::room).sum());
    }

    /** With only a string, s levels are zeros of the Airy function; with only a charge, they go as in hydrogen. */
    @Test
    void quarks() {
        double c = Potential.usual(Units.HADRON, Kind.QUARKS).kinetic();
        List<Level> string = new Radial(new Potential(Units.HADRON, 1, Kind.QUARKS, List.of(0.001, 0.9, 1.0))).levels();
        double[] airy = { 2.338107410, 4.087949444, 5.520559828 };
        for (int n = 0; n < 3; n++) {
            assertEquals(1 + airy[n] * Math.cbrt(c * 0.81), energy(string, 0, n), 2e-3);
        }
        List<Level> charge = new Radial(new Potential(Units.HADRON, 1, Kind.QUARKS, List.of(5.0, 0.001, 20.0))).levels();
        // The binding is mu kappa^2 / 2.
        assertEquals(20 - 12.5, energy(charge, 0, 0), 2e-3);
        assertEquals(20 - 12.5 / 4, energy(charge, 1, 0), 2e-3);
    }

    private static double grid(Potential v, Level level, int points) {
        double h = 20.0 / points;
        double low = -v.values().get(0);
        double high = 0;
        double c = v.kinetic() / (h * h);
        double[] effective = new double[points];
        for (int j = 1; j < points; j++) {
            effective[j] = v.effective(level.l(), level.twoJ(), j * h);
        }
        for (int i = 0; i < 45; i++) {
            double e = 0.5 * (low + high);
            int below = 0;
            double pivot = 1;
            for (int j = 1; j < points; j++) {
                pivot = 2 * c + effective[j] - e - (j == 1 ? 0 : c * c / pivot);
                below += pivot < 0 ? 1 : 0;
            }
            if (below > level.nodes()) {
                high = e;
            } else {
                low = e;
            }
        }
        return low;
    }

    @Test
    void everyKindInEveryUnits() {
        for (Units units : Units.values()) {
            for (Kind kind : Kind.in(units)) {
                Radial radial = new Radial(Potential.usual(units, kind));
                List<Level> levels = radial.levels();
                assertTrue(levels.size() > 3, units + " " + kind + " " + levels);
                for (Level v : levels) {
                    RadialWave w = radial.state(v);
                    RadialWave.Averages a = w.averages();
                    assertTrue(a.radial() > 0 && a.forbidden() >= 0 && a.forbidden() < 1, kind + " " + v + a);
                    assertEquals(v.nodes(), zeros(w), kind + " " + v);
                }
            }
        }
    }

    private static int zeros(RadialWave w) {
        int zeros = 0;
        double last = 1;
        double far = w.within(0.999999);
        for (int i = 1; i < 5000; i++) {
            double u = w.u(far * i / 5000);
            if (u * last < 0) {
                zeros++;
            }
            last = u == 0 ? last : u;
        }
        return zeros;
    }

    @Test
    void quickEnoughToDrag() {
        Potential v = Potential.usual(Units.NUCLEAR, Kind.WOODS_SAXON);
        for (int i = 0; i < 20; i++) {
            new Radial(v).levels();
        }
        long start = System.nanoTime();
        for (int i = 0; i < 10; i++) {
            new Radial(v).levels();
            new Radial(Potential.usual(Units.NATURAL, Kind.COULOMB)).levels();
        }
        double each = (System.nanoTime() - start) / 20e6;
        System.out.println("Milliseconds for all levels: " + each);
        assertTrue(each < 500, "took " + each + " ms");
    }
}
