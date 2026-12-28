package edu.cnu.mdi.central.view;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoManager;

import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Measured;
import edu.cnu.mdi.central.model.Orbital;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.central.model.RadialWave;
import edu.cnu.mdi.central.model.Scatter;
import edu.cnu.mdi.central.model.Scattering;
import edu.cnu.mdi.central.model.Study;
import edu.cnu.mdi.central.model.Wave;

/** The potential being studied, its levels, and which one is shown. The views all follow this. */
final class Workbench {

    private final List<Runnable> listeners = new ArrayList<>();
    private final UndoManager undo = new UndoManager();

    private Study study;
    private Radial radial;
    private List<Level> levels = List.of();
    private Wave wave;
    /** What a beam does at the energy shown, or null if it is not above zero. */
    private Scattering scattering;
    /** What a drag started from, or null when nothing is being dragged. */
    private Study dragged;

    Workbench(Study start) {
        study = start;
        solve();
    }

    void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }

    Study study() {
        return study;
    }

    Potential potential() {
        return study.potential();
    }

    /** All the levels found, lowest first. */
    List<Level> levels() {
        return levels;
    }

    /** The levels with one angular momentum, lowest first. */
    List<Level> levels(int l) {
        return levels.stream().filter(v -> v.l() == l).toList();
    }

    /** The levels with the l and the j shown, lowest first. */
    List<Level> mine() {
        return levels.stream().filter(v -> v.l() == l() && v.twoJ() == twoJ()).toList();
    }

    int l() {
        return study.l();
    }

    /** Twice the total angular momentum, or 0 if the spin does not matter. */
    int twoJ() {
        List<Integer> ways = radial.ways(l());
        return ways.contains(study.twoJ()) ? study.twoJ() : ways.get(0);
    }

    /** Twice each j there is for the l shown. */
    List<Integer> ways() {
        return radial.ways(l());
    }

    /** The potential energy for the l and j shown, with the energy of going around added. */
    double effective(double r) {
        return potential().effective(l(), twoJ(), r);
    }

    /** The measured energies to compare with, which may be none. */
    List<Measured> measured() {
        return study.measured();
    }

    /** The level that a measured one belongs to, or null if there is none. */
    Level match(Measured m) {
        return levels.stream().filter(v -> v.l() == m.l() && v.nodes() == m.nodes()
                && (v.twoJ() == m.twoJ() || v.twoJ() == 0 || m.twoJ() == 0)).findFirst().orElse(null);
    }

    /** How far the levels are from the measured ones, as a root mean square, or NaN if any is missing. */
    double miss() {
        double sum = 0;
        for (Measured m : measured()) {
            Level level = match(m);
            if (level == null) {
                return Double.NaN;
            }
            sum += (level.energy() - m.energy()) * (level.energy() - m.energy());
        }
        return Math.sqrt(sum / measured().size());
    }

    /** The level shown, or null for a trial energy. */
    Level level() {
        return levels.stream().filter(v -> v.is(l(), twoJ(), study.nodes())).findFirst().orElse(null);
    }

    double energy() {
        return wave.energy();
    }

    /** The bound state, the trial or the partial wave shown. */
    Wave wave() {
        return wave;
    }

    /** The bound state shown, or null. */
    RadialWave state() {
        return wave.isBound() ? (RadialWave) wave : null;
    }

    /** What a beam with the energy shown does, or null if the energy is not enough to get away. */
    Scattering scattering() {
        return scattering;
    }

    /** How scattering is shown. */
    Scatter scatter() {
        return study.scatter() == null ? Scatter.USUAL : study.scatter();
    }

    /**
     * Changes how scattering is shown.
     *
     * @throws IllegalArgumentException with the reason, if the result is not allowed
     */
    void show(Scatter next) {
        if (!next.equals(scatter())) {
            study = study.withScatter(next);
            if (scattering != null) {
                look();
            }
            changed();
        }
    }

    /** The highest energy in the plots of scattering, or 0 if nothing gets away. */
    double topEnergy() {
        return !potential().scatters() ? 0 : scatter().topFor(potential());
    }

    boolean dragging() {
        return dragged != null;
    }

    boolean chance() {
        return study.chance();
    }

    void showChance(boolean show) {
        if (show != chance()) {
            study = study.withChance(show);
            changed();
        }
    }

    /** How the state is shown in three dimensions, with an m that exists. */
    Orbital orbital() {
        Orbital o = study.orbital() == null ? Orbital.USUAL : study.orbital();
        int m = Math.max(-l(), Math.min(l(), o.m()));
        return m == o.m() ? o : o.withM(m);
    }

    void show(Orbital orbital) {
        if (!orbital.equals(orbital())) {
            study = study.withOrbital(orbital);
            changed();
        }
    }

    /** The level mixed in, or null if there is none or it does not exist in this potential. */
    Level mixed() {
        Orbital.Mix mix = orbital().mix();
        return mix == null || level() == null ? null : levels.stream()
                .filter(v -> v.l() == mix.l() && v.nodes() == mix.nodes() && v != level()
                        && (mix.twoJ() == 0 || v.twoJ() == 0 || v.twoJ() == mix.twoJ())).findFirst().orElse(null);
    }

    /** The radial wave of any level. */
    RadialWave wave(Level level) {
        return radial.state(level);
    }

    void select(Level level) {
        if (levels.contains(level) && level != level()) {
            show(level.l(), level.twoJ(), level.nodes(), 0);
        }
    }

    /** Changes the angular momentum, keeping the number of nodes if there is such a level. */
    void turn(int l) {
        if (l != l() && l >= 0 && l <= Radial.MOST_L) {
            // The same way round, if there is one.
            int next = twoJ() == 0 ? 0 : l > 0 && twoJ() < 2 * l() ? 2 * l - 1 : 2 * l + 1;
            show(l, next, study.nodes(), study.nodes() == Study.TRIAL ? study.energy() : energy());
        }
    }

    /** Changes the total angular momentum, given as twice its value. */
    void turnSpin(int twoJ) {
        if (twoJ != twoJ() && ways().contains(twoJ)) {
            show(l(), twoJ, study.nodes(), study.nodes() == Study.TRIAL ? study.energy() : energy());
        }
    }

    /** Shows the solution at any energy, brought into range if it is outside. */
    void tryEnergy(double energy) {
        if (Double.isFinite(energy)) {
            show(l(), twoJ(), Study.TRIAL, energy);
        }
    }

    void nearestLevel() {
        mine().stream()
                .min(java.util.Comparator.comparingDouble(v -> Math.abs(v.energy() - energy()))).ifPresent(this::select);
    }

    /** The next level above (1) or below (-1) the energy shown, with the same angular momentum, or null. */
    Level next(int way) {
        Level now = level();
        Level found = null;
        for (Level v : mine()) {
            if (now != null ? v.nodes() == now.nodes() + way
                    : way > 0 ? found == null && v.energy() > energy() : v.energy() < energy()) {
                found = v;
            }
        }
        return found;
    }

    private void show(int l, int twoJ, int nodes, double energy) {
        study = study.showing(l, twoJ, nodes, energy);
        look();
        changed();
    }

    /**
     * Changes the potential.
     *
     * @throws IllegalArgumentException with the reason, if the result is not allowed
     */
    void edit(String name, UnaryOperator<Potential> change) {
        Potential next = change.apply(potential());
        if (next.equals(potential())) {
            return;
        }
        Study before = study;
        study = study.withPotential(next);
        solve();
        if (dragged == null) {
            undo.addEdit(new Change(name, before, study, false));
        }
        changed();
    }

    /** Puts another study in place of this one. */
    void open(String name, Study next) {
        Study before = study;
        study = next;
        dragged = null;
        solve();
        undo.addEdit(new Change(name, before, study, true));
        changed();
    }

    /** From here to the end of the drag there is only one change to undo, and the axes keep still. */
    void beginDrag() {
        dragged = study;
    }

    void endDrag(String name) {
        Study before = dragged;
        dragged = null;
        if (before != null) {
            if (!before.potential().equals(study.potential())) {
                undo.addEdit(new Change(name, before, study, false));
            }
            changed();
        }
    }

    boolean canUndo() {
        return undo.canUndo();
    }

    boolean canRedo() {
        return undo.canRedo();
    }

    void undo() {
        if (undo.canUndo()) {
            undo.undo();
        }
    }

    void redo() {
        if (undo.canRedo()) {
            undo.redo();
        }
    }

    private void solve() {
        radial = new Radial(potential());
        levels = radial.levels();
        look();
    }

    /** Works out the wave, first moving to a level or an energy that exists if need be. */
    private void look() {
        List<Level> mine = mine();
        scattering = null;
        if (study.nodes() != Study.TRIAL && !mine.isEmpty()) {
            Level level = mine.get(Math.min(study.nodes(), mine.size() - 1));
            study = study.showing(l(), twoJ(), level.nodes(), 0);
            wave = radial.state(level);
            return;
        }
        double low = leastEnergy();
        double energy = study.nodes() == Study.TRIAL ? study.energy()
                : potential().repels() ? 0.25 * topEnergy() : 0.02 * low;
        energy = Math.max(low, Math.min(mostEnergy(), energy));
        if (potential().scatters()) {
            // Right at zero there is neither a wave that dies away nor one that wiggles.
            double least = 1e-6 * topEnergy();
            energy = energy >= 0 ? Math.max(least, energy) : Math.min(1e-6 * low, energy);
        }
        study = study.showing(l(), twoJ(), Study.TRIAL, energy);
        if (energy > 0 && potential().scatters()) {
            scattering = new Scattering(potential(), energy);
            wave = scattering.partial(l());
        } else {
            wave = radial.trial(l(), twoJ(), energy);
        }
    }

    /** The lowest energy that can be tried. */
    double leastEnergy() {
        Potential v = potential();
        return switch (v.kind()) {
            case COULOMB, SCREENED -> -4 * Math.abs(v.values().get(0)) * v.units().coulomb() / (2 * v.size());
            case WELL, WOODS_SAXON, NUCLEUS -> -1.1 * Math.abs(v.values().get(0));
            case QUARKS -> v.values().get(2) - 4 * (v.values().get(2) - v.at(2 * v.size()));
            case BOX -> 0;
            case OSCILLATOR -> 0;
        };
    }

    /** The highest energy that can be tried. */
    double mostEnergy() {
        if (potential().confines()) {
            double top = levels.get(levels.size() - 1).energy();
            return top + 0.1 * (top - Math.min(0, leastEnergy()));
        }
        // Without scattering it has to stay below zero.
        return potential().scatters() ? topEnergy() : 1e-6 * leastEnergy();
    }

    private final class Change extends AbstractUndoableEdit {

        private static final long serialVersionUID = 1L;
        private final String name;
        private final transient Study before;
        private final transient Study after;
        /** Whether this put another study in place of the one before. */
        private final boolean opened;

        Change(String name, Study before, Study after, boolean opened) {
            this.name = name;
            this.before = before;
            this.after = after;
            this.opened = opened;
        }

        @Override
        public String getPresentationName() {
            return name;
        }

        @Override
        public void undo() {
            super.undo();
            restore(before);
        }

        @Override
        public void redo() {
            super.redo();
            restore(after);
        }

        private void restore(Study state) {
            // Undoing an edit should not change how things are shown.
            study = opened ? state : state.withChance(study.chance()).withOrbital(study.orbital())
                    .withScatter(study.scatter());
            solve();
            changed();
        }
    }
}
