package edu.cnu.mdi.central.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Saving, and whether each lab does what its notes say. */
class StudyTest {

    private static Radial radial(int lab) {
        return new Radial(Study.lab(lab).potential());
    }

    private static Level find(Radial radial, String name) {
        return radial.levels().stream().filter(v -> v.name(radial.potential().units()).equals(name)).findFirst()
                .orElseThrow();
    }

    private static List<String> names(Radial radial) {
        return radial.levels().stream().map(v -> v.name(radial.potential().units())).toList();
    }

    private static RadialWave.Averages averages(Radial radial, String name) {
        return radial.state(find(radial, name)).averages();
    }

    /** The states in each group of levels that share an energy, without spin. */
    private static List<Integer> shells(Radial radial) {
        List<Integer> shells = new ArrayList<>();
        Level last = null;
        for (Level v : radial.levels()) {
            if (last != null && Radial.same(last, v)) {
                shells.set(shells.size() - 1, shells.get(shells.size() - 1) + v.states());
            } else {
                shells.add(v.states());
            }
            last = v;
        }
        return shells;
    }

    @Test
    void labsOpenAtALevelAndCanBeSaved() throws IOException {
        for (int i = 1; i <= Study.LABS; i++) {
            Study lab = Study.lab(i);
            assertEquals(lab, Study.fromJson(lab.toJson()));
            assertTrue(lab.notes().length() > 100 && !lab.title().isEmpty());
            if (lab.nodes() != Study.TRIAL) {
                assertTrue(radial(i).levels().stream().anyMatch(v -> v.is(lab.l(), lab.twoJ(), lab.nodes())),
                        "lab " + i);
            }
        }
        assertThrows(IllegalStateException.class, () -> Study.lab(Study.LABS + 1));
    }

    @Test
    void badFilesGiveAReason() {
        for (String bad : new String[] { "", "{}", "[1]", "{\"version\":2}", "{\"version\":1}",
                "{\"version\":1,\"kind\":\"COULOMB\"}", "{\"version\":1,\"kind\":\"COULOMB\",\"values\":[0]}",
                "{\"version\":1,\"kind\":\"COULOMB\",\"values\":[null]}",
                "{\"version\":1,\"kind\":\"WELL\",\"values\":[1]}",
                "{\"version\":1,\"kind\":\"COULOMB\",\"values\":[1],\"l\":9}",
                "{\"version\":1,\"kind\":\"COULOMB\",\"values\":[1],\"orbital\":{\"share\":2}}",
                "{\"version\":1,\"kind\":\"COULOMB\",\"values\":[1],\"orbital\":{\"mix\":{\"l\":1,\"m\":2}}}",
                "{\"version\":1,\"kind\":\"WELL\",\"values\":[1,1],\"scatter\":{\"top\":-2}}",
                "{\"version\":1,\"kind\":\"WOODS_SAXON\",\"values\":[50,5,9]}" }) {
            IOException e = assertThrows(IOException.class, () -> Study.fromJson(bad), bad);
            assertFalse(e.getMessage().isBlank());
        }
    }

    @Test
    void lab1MostLikelyIsTheBohrRadius() {
        Radial r = radial(1);
        RadialWave w = r.state(find(r, "1s"));
        assertEquals(0.0529177, w.mostLikely(), 1e-6);
        assertEquals(1.5 * 0.0529177, w.averages().r(), 1e-6);
    }

    @Test
    void lab2SharedEnergies() {
        assertEquals(List.of(1, 4, 9, 16, 25, 36, 49), shells(radial(2)));
    }

    @Test
    void lab3ScreeningLeavesTheLowestS() {
        Radial r = radial(3);
        assertTrue(find(r, "2s").energy() < find(r, "2p").energy());
        assertTrue(r.state(find(r, "2s")).averages().inverse() > 0 && r.state(find(r, "2s")).value(0) > 0);
        assertEquals(List.of("1s", "2s"), names(new Radial(r.potential().with(1, 4))));
        assertEquals(List.of("1s"), names(new Radial(r.potential().with(1, 2))));
        assertEquals(List.of(), names(new Radial(r.potential().with(1, 0.8))));
    }

    @Test
    void lab4LessTurningGetsCloserAndFurther() {
        Radial r = radial(4);
        assertTrue(averages(r, "3s").r() > averages(r, "3p").r() && averages(r, "3p").r() > averages(r, "3d").r());
        assertTrue(r.state(find(r, "3s")).within(0.01) < r.state(find(r, "3p")).within(0.01));
        assertEquals(0, averages(r, "3s").around());
        assertTrue(averages(r, "3d").around() > averages(r, "3d").radial());
    }

    @Test
    void lab5TheTrialTurnsOverAtEachLevel() {
        Radial r = radial(5);
        List<Level> p = r.levels().stream().filter(v -> v.l() == 1).toList();
        assertEquals(2, p.size());
        assertTrue(Study.lab(5).energy() < p.get(0).energy());
        for (Level v : p) {
            RadialWave under = r.trial(1, v.energy() - 0.1);
            RadialWave over = r.trial(1, v.energy() + 0.1);
            assertTrue(under.u(3) * over.u(3) < 0);
            assertTrue(Math.abs(under.u(3)) > 0.3);
        }
    }

    @Test
    void lab6OrderAndSizes() {
        Radial r = radial(6);
        assertEquals(List.of("1s", "2p", "3d", "2s"), names(r).subList(0, 4));
        double e = find(r, "1s").energy();
        assertEquals(4 * e, find(r, "2s").energy(), 1e-6);
        assertEquals(9 * e, find(r, "3s").energy(), 1e-6);
        assertEquals(4 * e, find(new Radial(r.potential().with(0, 0.5)), "1s").energy(), 1e-6);
    }

    @Test
    void lab7Shells() {
        Radial r = radial(7);
        assertTrue(Radial.same(find(r, "2s"), find(r, "3d")));
        int total = 0;
        List<Integer> filled = new ArrayList<>();
        for (int states : shells(r).subList(0, 4)) {
            total += 2 * states;
            filled.add(total);
        }
        assertEquals(List.of(2, 8, 20, 40), filled);
        assertEquals(find(r, "2s").energy() / 2, averages(r, "2s").potential(), 1e-7);
    }

    @Test
    void lab8MostlyOutside() {
        Radial r = radial(8);
        assertEquals(1, r.levels().size());
        assertTrue(averages(r, "1s").forbidden() > 0.5);
        assertEquals(0, new Radial(r.potential().with(0, 1.23)).levels().size());
        assertEquals(1, new Radial(r.potential().with(0, 1.24)).levels().size());
    }

    @Test
    void lab9OrderInANucleus() {
        Radial r = radial(9);
        assertEquals(List.of("1s", "1p", "1d", "2s"), names(r).subList(0, 4));
        double usual = find(r, "2s").energy() - find(r, "1d").energy();
        double sharp = gap(r.potential().with(2, 0.2));
        double soft = gap(r.potential().with(2, 1.2));
        assertTrue(sharp > usual && usual > soft, sharp + " " + usual + " " + soft);
    }

    private static double gap(Potential v) {
        Radial r = new Radial(v);
        return find(r, "2s").energy() - find(r, "1d").energy();
    }

    @Test
    void lab10Muon() {
        Radial muon = radial(10);
        Radial electron = radial(1);
        double times = 185.84;
        assertEquals(times, find(muon, "1s").energy() / find(electron, "1s").energy(), 1e-5);
        assertEquals(times, averages(electron, "1s").r() / averages(muon, "1s").r(), 1e-4);
        assertEquals(1, averages(muon, "1s").center() / averages(electron, "1s").center() / Math.pow(times, 3), 1e-5);
    }

    private static Cloud cloud(int lab) {
        return cloud(Study.lab(lab), Study.lab(lab).potential());
    }

    private static Cloud cloud(Study study, Potential v) {
        Radial r = new Radial(v);
        Orbital o = study.orbital();
        RadialWave first = r.state(find(r, study.l(), study.nodes()));
        Harmonic harmonic = new Harmonic(study.l(), o.m(), o.lobes());
        return o.mix() == null ? new Cloud(first, harmonic) : new Cloud(first, harmonic,
                r.state(find(r, o.mix().l(), o.mix().nodes())), new Harmonic(o.mix().l(), o.mix().m(), o.lobes()));
    }

    private static Level find(Radial r, int l, int nodes) {
        return r.levels().stream().filter(v -> v.l() == l && v.nodes() == nodes).findFirst().orElseThrow();
    }

    /** The surfaces of all the labs have to be closed. */
    @Test
    void orbitalLabsFit() {
        for (int i = 11; i <= 16; i++) {
            Cloud cloud = cloud(i);
            Cloud.Moment moment = cloud.cube(40).at(1);
            assertTrue(moment.closed(moment.edge(Orbital.MOST_SHARE)), "lab " + i);
        }
    }

    @Test
    void lab12PhaseGoesOnceAround() {
        double[] v = new double[2];
        Harmonic plus = new Harmonic(1, 1, false);
        double start = Double.NaN;
        for (int i = 0; i < 8; i++) {
            double phi = i * Math.PI / 4;
            plus.at(Math.cos(phi), Math.sin(phi), 0, v);
            double phase = Math.atan2(v[1], v[0]);
            start = i == 0 ? phase : start;
            assertEquals(0, Math.sin((phase - start - phi) / 2), 1e-12);
            assertEquals(Math.sqrt(3 / (8 * Math.PI)), Math.hypot(v[0], v[1]), 1e-12);
        }
    }

    /** Signs along a line out from the center, and what is left inside a surface that holds little. */
    @Test
    void lab13Layers() {
        Radial r = radial(13);
        RadialWave w = r.state(find(r, "3s"));
        int turns = 0;
        for (double x = 0.1; x < 20; x += 0.1) {
            turns += w.value(x) * w.value(x + 0.1) < 0 ? 1 : 0;
        }
        assertEquals(2, turns);
        Cloud cloud = cloud(13);
        Cloud.Moment moment = cloud.cube(96).at(0);
        double atCenter = w.value(0) / Math.sqrt(4 * Math.PI);
        assertTrue(moment.edge(0.9) < 0.1 * atCenter);
        // The outer layer has the most of the chance but is thin, so it is gone first.
        double outer = 0;
        for (double x = 7.2; x < 20; x += 0.1) {
            outer = Math.max(outer, Math.abs(w.value(x)) / Math.sqrt(4 * Math.PI));
        }
        assertTrue(moment.edge(0.1) > outer);
        assertTrue(w.within(0.02) > 0.5);
    }

    @Test
    void lab14LightGoesOneWavelengthInAPeriod() {
        double period = 2 * Math.PI / Math.abs(cloud(14).rate());
        assertEquals(121.5, 299.792458 * period, 0.1);
        assertEquals(period, 2 * Math.PI / Math.abs(cloud(15).rate()), 1e-9);
    }

    @Test
    void lab16StandsStillUntilScreened() {
        Study lab = Study.lab(16);
        assertEquals(0, cloud(16).rate(), 1e-8);
        double wide = cloud(lab, new Potential(Units.NATURAL, 1, Kind.SCREENED, List.of(1.0, 10.0))).rate();
        double narrow = cloud(lab, new Potential(Units.NATURAL, 1, Kind.SCREENED, List.of(1.0, 6.0))).rate();
        assertTrue(wide > 1e-3 && narrow > wide, wide + " " + narrow);
    }

    private static Scattering beam(int lab) {
        return new Scattering(Study.lab(lab).potential(), Study.lab(lab).energy());
    }

    private static Scattering beam(int lab, double energy) {
        return new Scattering(Study.lab(lab).potential(), energy);
    }

    private static double deg(double degrees) {
        return Math.toRadians(degrees);
    }

    @Test
    void scatteringLabsFit() {
        for (int i = 17; i <= 24; i++) {
            Study lab = Study.lab(i);
            double top = lab.scatter().topFor(lab.potential());
            assertEquals(lab.scatter().top(), top, "lab " + i);
            assertTrue(lab.energy() > 0 && lab.energy() < top, "lab " + i);
        }
    }

    @Test
    void lab17PullsAhead() {
        assertTrue(beam(17, 4).shift(0) > beam(17, 50).shift(0));
        assertEquals(radial(17).levels(0, 9).size(), beam(17, 1e-5).shift(0) / Math.PI, 0.02);
        Potential push = Study.lab(17).potential().flipped();
        assertTrue(new Scattering(push, 4).shift(0) < 0);
    }

    @Test
    void lab18TwiceTheDisk() {
        assertEquals(4, beam(18, 1e-4).total() / Math.PI, 0.05);
        double fast = beam(18, 200).total() / Math.PI;
        assertTrue(fast > 2 && fast < 2.4, "" + fast);
        Scattering s = beam(18);
        assertTrue(s.differential(0) > 10 * s.differential(1));
    }

    @Test
    void lab19Resonance() {
        assertTrue(radial(19).levels(3, 1).isEmpty());
        assertEquals(0.5, beam(19, 1.07).shift(3) / Math.PI, 0.15);
        assertTrue(beam(19, 1.07).part(3) > 5 * beam(19, 0.8).part(3));
        assertTrue(beam(19, 1.07).part(3) > 5 * beam(19, 1.5).part(3));
        assertTrue(Math.abs(beam(19, 1.07).partial(3).u(0.7)) > 3 * Math.abs(beam(19, 0.8).partial(3).u(0.7)));
        assertFalse(new Radial(Study.lab(19).potential().with(0, 17)).levels(3, 1).isEmpty());
        // The sweep has to put points on a peak even when it is far narrower than the first points are apart.
        Sweep sweep = Sweep.of(Study.lab(19).potential().with(0, 16.55), 4);
        double most = sweep.points().stream().mapToDouble(p -> p.parts()[3] * p.energy() / (14 * Math.PI)).max()
                .orElse(0);
        assertEquals(1, most, 0.02);
    }

    @Test
    void lab20Transparent() {
        double least = 9;
        double at = 0;
        for (double e = 0.5; e < 6; e += 0.05) {
            double total = beam(20, e).total();
            if (total < least) {
                least = total;
                at = e;
            }
        }
        double slow = beam(20, 0.01).total();
        assertTrue(at > 1.5 && at < 3 && least < slow / 80 && least > slow / 150, at + " " + slow / least);
        double low = 0.5;
        double high = 10;
        while (high - low > 1e-9) {
            double mid = 0.5 * (low + high);
            if (beam(20, mid).shift(0) > Math.PI) {
                low = mid;
            } else {
                high = mid;
            }
        }
        assertTrue(low > 6 && low < 8, "" + low);
        assertEquals(0, beam(20, low).part(0), 1e-9);
    }

    @Test
    void lab21NeutronAndProton() {
        Potential opposite = Study.lab(21).potential();
        Potential parallel = opposite.with(0, 26);
        assertTrue(new Radial(opposite).levels().isEmpty());
        assertEquals(1, new Radial(parallel).levels().size());
        assertTrue(Scattering.length(opposite) < -20);
        assertEquals(5.42, Scattering.length(parallel), 0.05);
        double barns = (new Scattering(opposite, 1e-4).total() + 3 * new Scattering(parallel, 1e-4).total()) / 400;
        assertEquals(20, barns, 2.5);
    }

    /** The angle in degrees where the peak straight ahead has dropped to half. */
    private static double halfWidth(Scattering s) {
        double x = 0;
        while (s.differential(deg(x)) > 0.5 * s.differential(0)) {
            x += 0.05;
        }
        return x;
    }

    private static List<Double> dips(Scattering s) {
        List<Double> dips = new ArrayList<>();
        for (double x = 1; x < 90; x += 0.25) {
            double here = s.differential(deg(x));
            if (here < s.differential(deg(x - 0.25)) && here < s.differential(deg(x + 0.25))) {
                dips.add(x);
            }
        }
        return dips;
    }

    @Test
    void lab22DipsGiveTheRadius() {
        List<Double> dips = dips(beam(22));
        assertTrue(dips.size() >= 4, dips.toString());
        double apart = (dips.get(4) - dips.get(0)) / 4;
        assertEquals(180 / (beam(22).k() * 7.4), apart, 2, dips.toString());
        assertTrue(halfWidth(new Scattering(Study.lab(22).potential().with(1, 5), 50)) > 1.2 * halfWidth(beam(22)));
        assertTrue(beam(22).differential(0) > 20 * beam(22).differential(deg(20)));
    }

    @Test
    void lab23Rutherford() {
        Potential gold = Study.lab(23).potential();
        assertEquals(5, gold.at(45.5), 0.01);
        assertTrue(beam(23).differential(deg(10)) > 1e4 * beam(23).differential(Math.PI));
        // Nothing gets close, and the wave is about as large as the beam far out.
        Beam beam = Beam.of(beam(23), 160);
        int middle = 80 + 160 * 80;
        assertTrue(Math.hypot(beam.re()[middle], beam.im()[middle]) < 1e-6);
        assertEquals(1, Math.hypot(beam.re()[8 + 160 * 150], beam.im()[8 + 160 * 150]), 0.5);
    }

    @Test
    void lab24BornGetsBetter() {
        double slow = beam(24, 10).born(1) / beam(24, 10).differential(1);
        double fast = beam(24, 3000).born(1) / beam(24, 3000).differential(1);
        assertTrue(Math.abs(slow - 1) > 0.15 && Math.abs(fast - 1) < 0.04, slow + " " + fast);
        Scattering push = new Scattering(Study.lab(24).potential().flipped(), 10);
        assertEquals(beam(24, 10).born(1), push.born(1), 1e-12);
        assertTrue(Math.abs(push.differential(1) / beam(24, 10).differential(1) - 1) > 0.1);
    }

    private static double miss(Study lab) {
        List<Level> levels = new Radial(lab.potential()).levels();
        double sum = 0;
        for (Measured m : lab.measured()) {
            double e = levels.stream().filter(v -> v.is(m.l(), m.twoJ(), m.nodes())).findFirst().orElseThrow().energy();
            sum += (e - m.energy()) * (e - m.energy());
        }
        return Math.sqrt(sum / lab.measured().size());
    }

    private static List<Integer> magic(Potential v) {
        return Shell.of(new Radial(v).levels()).stream().map(Shell::count).toList();
    }

    @Test
    void lab25Deuteron() {
        Study lab = Study.lab(25);
        Radial r = new Radial(lab.potential());
        assertEquals(1, r.levels().size());
        assertTrue(miss(lab) < 0.001);
        RadialWave.Averages a = r.state(r.levels().get(0)).averages();
        assertEquals(1.95, a.rms() / 2, 0.01);
        assertEquals(0.63, a.forbidden(), 0.01);
        assertEquals(5.41, Scattering.length(lab.potential()), 0.02);
    }

    @Test
    void lab26MagicNumbers() {
        Potential v = Study.lab(26).potential();
        System.out.println("Magic with spin " + magic(v) + ", without " + magic(v.with(3, 0)));
        assertTrue(magic(v).containsAll(List.of(2, 8, 20, 28, 50)), magic(v).toString());
        assertFalse(magic(v.with(3, 0)).contains(28));
        assertFalse(magic(v.with(3, 0)).contains(50));
        assertEquals(List.of(2, 10, 28), magic(Potential.usual(Units.ATOMIC, Kind.COULOMB)).subList(0, 3));
        assertEquals(List.of(2, 8, 20, 40), magic(Potential.usual(Units.NUCLEAR, Kind.OSCILLATOR)).subList(0, 4));
        assertTrue(magic(v.with(3, 0)).contains(40));
        List<Level> all = new Radial(v).levels();
        double p = all.stream().filter(x -> x.is(1, 1, 0)).findFirst().orElseThrow().energy()
                - all.stream().filter(x -> x.is(1, 3, 0)).findFirst().orElseThrow().energy();
        double f = all.stream().filter(x -> x.is(3, 5, 0)).findFirst().orElseThrow().energy()
                - all.stream().filter(x -> x.is(3, 7, 0)).findFirst().orElseThrow().energy();
        assertTrue(f > 2 * p);
    }

    @Test
    void lab27Lead() {
        Study lab = Study.lab(27);
        System.out.println("Lead: magic " + magic(lab.potential()) + ", without spin "
                + magic(lab.potential().with(3, 0)) + ", miss " + miss(lab));
        assertTrue(miss(lab) < 0.33);
        assertTrue(magic(lab.potential()).containsAll(List.of(82, 126)), magic(lab.potential()).toString());
        assertFalse(magic(lab.potential().with(3, 0)).contains(126));
    }

    @Test
    void labs28And29Quarks() {
        Study charm = Study.lab(28);
        Study bottom = Study.lab(29);
        assertTrue(miss(charm) < 0.016, "charm " + miss(charm));
        assertTrue(miss(bottom) < 0.008, "bottom " + miss(bottom));
        Radial c = new Radial(charm.potential());
        Radial b = new Radial(bottom.potential());
        assertTrue(find(c, "2s").energy() > find(c, "1p").energy());
        double v2 = (averages(c, "1s").radial() + averages(c, "1s").around()) / 1.5;
        System.out.println("v2/c2 " + v2 + " rms " + averages(c, "1s").rms() + " "
                + averages(b, "1s").rms());
        assertTrue(averages(b, "1s").rms() < 0.6 * averages(c, "1s").rms());
        assertEquals(2, c.levels().stream().filter(v -> v.l() == 0 && v.energy() < 3.73).count());
        assertEquals(3, b.levels().stream().filter(v -> v.l() == 0 && v.energy() < 10.56).count());
    }

    @Test
    void measuredLevelsAreChecked() {
        String start = "{\"version\":1,\"kind\":\"COULOMB\",\"values\":[1],\"measured\":";
        for (String bad : new String[] { "[null]}", "[{}]}", "[{\"name\":\"a\",\"l\":9}]}",
                "[{\"name\":\"a\",\"l\":1,\"twoJ\":7}]}" }) {
            IOException e = assertThrows(IOException.class, () -> Study.fromJson(start + bad), bad);
            assertFalse(e.getMessage().isBlank());
        }
        assertThrows(IOException.class, () -> Study.fromJson("{\"version\":1,\"kind\":\"QUARKS\",\"values\":[1,1,1]}"));
    }
}
