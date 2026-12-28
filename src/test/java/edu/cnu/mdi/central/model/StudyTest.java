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
                assertTrue(radial(i).levels().stream().anyMatch(v -> v.l() == lab.l() && v.nodes() == lab.nodes()),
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
        for (int i = 11; i <= Study.LABS; i++) {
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
}
