package edu.cnu.mdi.central.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.central.model.Study;
import edu.cnu.mdi.central.model.Units;

class WorkbenchTest {

    @Test
    void movesBetweenLevelsAndTrials() {
        Workbench bench = new Workbench(Study.lab(5));
        assertNull(bench.level());
        assertNotNull(bench.next(1));
        assertNull(bench.next(-1));
        bench.nearestLevel();
        assertEquals(0, bench.level().nodes());
        bench.select(bench.next(1));
        assertEquals(1, bench.level().nodes());
        assertNull(bench.next(1));
        bench.turn(3);
        assertEquals(3, bench.level().l());
        assertEquals(0, bench.level().nodes());
        bench.tryEnergy(-1e9);
        assertNull(bench.level());
        assertTrue(bench.energy() < -25);
        bench.tryEnergy(1e9);
        assertEquals(bench.topEnergy(), bench.energy());
        assertNotNull(bench.scattering());
        bench.tryEnergy(Double.NaN);
        assertNotNull(bench.scattering());
        bench.select(bench.next(-1));
        assertNull(bench.scattering());
    }

    @Test
    void losesTheLevelWhenTheWellIsTooShallow() {
        Workbench bench = new Workbench(Study.lab(8));
        bench.edit("Change", v -> v.with(0, 1.0));
        assertNull(bench.level());
        assertTrue(bench.levels().isEmpty());
        assertFalse(bench.wave().isBound());
        bench.undo();
        assertNotNull(bench.level());
        bench.redo();
        assertNull(bench.level());
    }

    @Test
    void oneUndoForADrag() {
        Workbench bench = new Workbench(Study.lab(6));
        Potential before = bench.potential();
        bench.beginDrag();
        for (int i = 1; i < 6; i++) {
            double radius = 1 + 0.1 * i;
            bench.edit("Change", v -> v.with(0, radius));
        }
        bench.endDrag("Change");
        bench.showChance(true);
        bench.undo();
        assertEquals(before, bench.potential());
        assertTrue(bench.chance(), "undo leaves the plot alone");
        assertFalse(bench.canUndo());
        assertThrows(IllegalArgumentException.class, () -> bench.edit("Change", v -> v.with(0, -1)));
        assertEquals(before, bench.potential());
    }

    @Test
    void panelFollowsAndRefuses() {
        Workbench bench = new Workbench(Study.lab(9));
        assertEquals("3.5", new EditPanel(new Workbench(Study.lab(7))).energy.getText());
        EditPanel panel = new EditPanel(bench);
        bench.addListener(panel::update);
        panel.numbers[2].setText("9");
        panel.numbers[2].postActionEvent();
        assertTrue(panel.problem.getText().contains("edge width"), panel.problem.getText());
        assertEquals("0.65", panel.numbers[2].getText());
        panel.numbers[0].setText("deep");
        panel.numbers[0].postActionEvent();
        assertTrue(panel.problem.getText().contains("not a number"));
        panel.numbers[0].setText("40");
        panel.numbers[0].postActionEvent();
        assertEquals(40, bench.potential().values().get(0));
        panel.sliders[1].setValue(500);
        assertEquals(5, bench.potential().values().get(1), 1e-9);
        panel.kind.setSelectedItem(Kind.COULOMB);
        assertEquals(Kind.COULOMB, bench.potential().kind());
        panel.units.setSelectedItem(Units.ATOMIC);
        assertEquals(-13.6057, bench.levels().get(0).energy(), 1e-3);
        for (int i = 0; i < 5; i++) {
            bench.undo();
        }
        assertEquals(Study.lab(9).potential(), bench.potential());
    }

    /** The plots must have sensible axes for every kind, every l and any numbers the sliders give. */
    @Test
    void plotsHaveSensibleAxes() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(WorkbenchTest::sweep);
    }

    private static void sweep() {
        Workbench bench = new Workbench(Study.lab(1));
        PlotStack plots = new PlotStack(bench);
        bench.addListener(plots::update);
        for (Units units : Units.values()) {
            for (Kind kind : Kind.values()) {
                for (double factor : new double[] { 1 / 25.0, 1, 25 }) {
                    Potential usual = Potential.usual(units, kind);
                    bench.edit("Change", v -> usual.with(0, usual.values().get(0) * factor));
                    if (!bench.potential().confines()) {
                        for (double share : new double[] { 0, 0.01, 1 }) {
                            bench.tryEnergy(share * bench.topEnergy());
                            check(plots, bench, units + " " + kind + " " + factor + " beam " + share);
                        }
                        if (bench.potential().repels() || kind.needs().get(0).signed()) {
                            bench.edit("Change", Potential::flipped);
                            check(plots, bench, units + " " + kind + " " + factor + " pushes");
                            bench.tryEnergy(-1);
                            check(plots, bench, units + " " + kind + " " + factor + " pushes, below zero");
                            bench.edit("Change", Potential::flipped);
                        }
                        bench.nearestLevel();
                    }
                    for (int l = 0; l <= Radial.MOST_L; l += 2) {
                        bench.turn(l);
                        String what = units + " " + kind + " " + factor + " l=" + l;
                        check(plots, bench, what);
                        double energy = bench.energy();
                        bench.tryEnergy(0.9 * energy);
                        check(plots, bench, what + " trial");
                        bench.nearestLevel();
                    }
                    bench.turn(0);
                }
            }
        }
        plots.shutDown();
    }

    private static void check(PlotStack plots, Workbench bench, String what) {
        double top = plots.energies.getParameters().getManualYMax();
        double bottom = plots.energies.getParameters().getManualYMin();
        assertTrue(bench.energy() >= bottom && bench.energy() <= top, what + ": " + bench.energy() + " in " + bottom
                + " to " + top);
        for (WavePlot plot : new WavePlot[] { plots.wave, plots.below }) {
            double most = plot.getParameters().getManualYMax();
            assertTrue(most > 0 && Double.isFinite(most), what);
        }
    }

    @Test
    void orbitalsFollowTheLevel() {
        Workbench bench = new Workbench(Study.lab(14));
        assertEquals("2p", bench.mixed().name(Units.ATOMIC));
        bench.select(bench.mixed());
        assertNull(bench.mixed(), "a level cannot be mixed with itself");
        bench.select(bench.levels(2).get(0));
        bench.show(bench.orbital().withM(-2));
        assertEquals(-2, bench.orbital().m());
        bench.turn(1);
        assertEquals(-1, bench.orbital().m());
        assertNull(new Workbench(Study.lab(1)).mixed());
        Workbench well = new Workbench(Study.lab(5));
        well.show(Study.lab(14).orbital());
        assertNull(well.mixed(), "a trial cannot be mixed");
    }

    @Test
    void scatteringChoices() {
        Workbench bench = new Workbench(Study.lab(17));
        assertNotNull(bench.scattering());
        assertNull(bench.state());
        bench.show(bench.scatter().withTop(3));
        assertEquals(3, bench.energy(), "the energy stays in the plot");
        EditPanel panel = new EditPanel(bench);
        bench.addListener(panel::update);
        assertTrue(panel.state.getText().contains("Scattering"));
        panel.repels.doClick();
        assertEquals(-25, bench.potential().values().get(0));
        assertTrue(bench.scattering().shift(0) < 0);
        panel.sliders[0].setValue(600);
        assertTrue(bench.potential().values().get(0) < -25);
        bench.undo();
        bench.undo();
        assertEquals(Study.lab(17).potential(), bench.potential());
        assertEquals(3, bench.scatter().top(), "undo leaves the plot alone");
        panel.kind.setSelectedItem(Kind.BOX);
        assertNull(bench.scattering());
        assertFalse(panel.repels.isVisible());
        // A push has no levels, so it starts with a beam.
        Workbench push = new Workbench(Study.lab(1));
        push.edit("Change", Potential::flipped);
        assertNotNull(push.scattering());
    }

    @Test
    void levelNames() {
        assertEquals("2p", new Level(1, 0, 0).name(Units.ATOMIC));
        assertEquals("1p", new Level(1, 0, 0).name(Units.NUCLEAR));
        assertEquals("4f", new Level(3, 0, 0).name(Units.NATURAL));
    }
}
