package edu.cnu.mdi.central.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class CloudTest {

    /** Gauss points would be exact, but a fine even grid is simple and good enough. */
    private static double overlap(Harmonic a, Harmonic b) {
        int across = 400;
        int around = 32;
        double sum = 0;
        double[] u = new double[2];
        double[] v = new double[2];
        for (int i = 0; i < across; i++) {
            double z = -1 + (i + 0.5) * 2 / across;
            double s = Math.sqrt(1 - z * z);
            for (int j = 0; j < around; j++) {
                double phi = 2 * Math.PI * j / around;
                a.at(s * Math.cos(phi), s * Math.sin(phi), z, u);
                b.at(s * Math.cos(phi), s * Math.sin(phi), z, v);
                sum += u[0] * v[0] + u[1] * v[1];
            }
        }
        return sum * 2 / across * 2 * Math.PI / around;
    }

    @Test
    void harmonicsAreOrthonormal() {
        for (boolean lobes : new boolean[] { true, false }) {
            for (int l = 0; l <= Radial.MOST_L; l++) {
                for (int m = -l; m <= l; m++) {
                    Harmonic one = new Harmonic(l, m, lobes);
                    assertEquals(1, overlap(one, one), 2e-3, l + " " + m);
                    if (m > -l) {
                        assertEquals(0, overlap(one, new Harmonic(l, m - 1, lobes)), 2e-3);
                    }
                    if (l >= 2 && Math.abs(m) <= l - 2) {
                        assertEquals(0, overlap(one, new Harmonic(l - 2, m, lobes)), 2e-3);
                    }
                }
            }
        }
    }

    @Test
    void harmonicsAgreeWithFormulas() {
        double x = 0.48;
        double y = 0.6;
        double z = 0.64;
        double[] v = new double[2];
        new Harmonic(1, 1, true).at(x, y, z, v);
        assertEquals(Math.sqrt(3 / (4 * Math.PI)) * x, v[0], 1e-12);
        new Harmonic(1, -1, true).at(x, y, z, v);
        assertEquals(Math.sqrt(3 / (4 * Math.PI)) * y, v[0], 1e-12);
        new Harmonic(2, 0, true).at(x, y, z, v);
        assertEquals(Math.sqrt(5 / (16 * Math.PI)) * (3 * z * z - 1), v[0], 1e-12);
        new Harmonic(2, -2, true).at(x, y, z, v);
        assertEquals(Math.sqrt(15 / (4 * Math.PI)) * x * y, v[0], 1e-12);
        new Harmonic(1, 1, false).at(x, y, z, v);
        assertEquals(-Math.sqrt(3 / (8 * Math.PI)) * x, v[0], 1e-12);
        assertEquals(-Math.sqrt(3 / (8 * Math.PI)) * y, v[1], 1e-12);
        new Harmonic(2, -1, false).at(x, y, z, v);
        assertEquals(Math.sqrt(15 / (8 * Math.PI)) * x * z, v[0], 1e-12);
        assertEquals(-Math.sqrt(15 / (8 * Math.PI)) * y * z, v[1], 1e-12);
        assertEquals("dx\u00b2\u2212y\u00b2", Harmonic.name(2, 2, true));
        assertEquals("px", Harmonic.name(1, 1, true));
        assertEquals("m = \u22121", Harmonic.name(1, -1, false));
        assertEquals("sin 2\u03c6", Harmonic.name(3, -2, true));
    }

    private static Level level(Radial radial, int l, int nodes) {
        return radial.levels().stream().filter(v -> v.l() == l && v.nodes() == nodes).findFirst().orElseThrow();
    }

    private static double chance(Cloud.Moment moment, double size) {
        double sum = 0;
        for (float v : moment.size()) {
            sum += v * v;
        }
        return sum * Math.pow(2 * size / (moment.nx() - 1), 3);
    }

    @Test
    void surfaceHoldsTheShareAsked() {
        Radial radial = new Radial(Potential.usual(Units.NATURAL, Kind.COULOMB));
        RadialWave s = radial.state(level(radial, 0, 0));
        Cloud cloud = new Cloud(s, new Harmonic(0, 0, true));
        Cloud.Moment moment = cloud.cube(90).at(0);
        assertEquals(1, chance(moment, cloud.size()), 0.01);
        for (double share : new double[] { 0.3, 0.8, 0.95 }) {
            double r = s.within(share);
            assertEquals(Math.exp(-r) / Math.sqrt(Math.PI), moment.edge(share), 0.03 * Math.exp(-r));
        }
    }

    /** Whatever is chosen, the surface must not run out of the cube. */
    @Test
    void surfacesAreClosed() {
        for (Units units : Units.values()) {
            for (Kind kind : Kind.in(units)) {
                Radial radial = new Radial(Potential.usual(units, kind));
                for (Level v : radial.levels()) {
                    for (int m : new int[] { 0, v.l() }) {
                        Cloud cloud = new Cloud(radial.state(v), new Harmonic(v.l(), m, true));
                        Cloud.Moment moment = cloud.cube(24).at(0);
                        assertTrue(moment.closed(moment.edge(Orbital.MOST_SHARE)), units + " " + kind + " " + v + " " + m);
                    }
                }
            }
        }
    }

    /** The average place along x, y and z. */
    private static double[] center(Cloud.Moment moment, double size) {
        int n = moment.nx();
        double step = 2 * size / (n - 1);
        double[] sum = new double[3];
        for (int i = 0; i < moment.size().length; i++) {
            double chance = moment.size()[i] * moment.size()[i] * step * step * step;
            sum[0] += chance * (-size + i % n * step);
            sum[1] += chance * (-size + i / n % n * step);
            sum[2] += chance * (-size + i / (n * n) * step);
        }
        return sum;
    }

    /** The average z of 1s + 2p in hydrogen swings by 2^7 sqrt(2) / 3^5 Bohr radii. */
    @Test
    void mixtureSwings() {
        Radial radial = new Radial(Potential.usual(Units.NATURAL, Kind.COULOMB));
        RadialWave s = radial.state(level(radial, 0, 0));
        RadialWave p = radial.state(level(radial, 1, 0));
        Cloud cloud = new Cloud(s, new Harmonic(0, 0, true), p, new Harmonic(1, 0, true));
        assertEquals(0.375, cloud.rate(), 1e-7);
        Cloud.Samples samples = cloud.cube(80);
        double swing = 128 * Math.sqrt(2) / 243;
        for (double phase : new double[] { 0, 1, 2.5, 4 }) {
            Cloud.Moment moment = samples.at(phase);
            assertEquals(1, chance(moment, cloud.size()), 0.01);
            double[] at = center(moment, cloud.size());
            assertEquals(swing * Math.cos(phase), at[2], 0.015);
            assertEquals(0, at[0], 1e-6);
        }
    }

    /** With m = 1 it goes around counterclockwise seen from above, and with m = -1 the other way. */
    @Test
    void mixtureGoesAround() {
        Radial radial = new Radial(Potential.usual(Units.NATURAL, Kind.COULOMB));
        RadialWave s = radial.state(level(radial, 0, 0));
        RadialWave p = radial.state(level(radial, 1, 0));
        for (int m : new int[] { 1, -1 }) {
            Cloud cloud = new Cloud(s, new Harmonic(0, 0, false), p, new Harmonic(1, m, false));
            Cloud.Samples samples = cloud.cube(50);
            double[] a = center(samples.at(0), cloud.size());
            double[] b = center(samples.at(0.5), cloud.size());
            double turned = Math.atan2(a[0] * b[1] - a[1] * b[0], a[0] * b[0] + a[1] * b[1]);
            assertEquals(0.5 * m, turned, 1e-3);
        }
    }

    @Test
    void slicesMatchTheWave() {
        Radial radial = new Radial(Potential.usual(Units.NATURAL, Kind.COULOMB));
        RadialWave p = radial.state(level(radial, 1, 0));
        Cloud cloud = new Cloud(p, new Harmonic(1, 0, true));
        int n = 21;
        Cloud.Moment xz = cloud.slice(Cloud.Plane.XZ, n).at(0);
        Cloud.Moment xy = cloud.slice(Cloud.Plane.XY, n).at(0);
        double z = cloud.size();
        double top = z * Math.exp(-z / 2) / (4 * Math.sqrt(2 * Math.PI));
        assertEquals(top, xz.re()[n / 2 + n * (n - 1)], 1e-6);
        assertEquals(-top, xz.re()[n / 2], 1e-6);
        for (float v : xy.size()) {
            assertEquals(0, v, 1e-12, "pz is zero in the x-y plane");
        }
        assertEquals(List.of("x", "z"), List.of(Cloud.Plane.XZ.across(), Cloud.Plane.XZ.up()));
    }
}
