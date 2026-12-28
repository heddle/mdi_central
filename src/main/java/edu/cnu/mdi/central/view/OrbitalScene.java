package edu.cnu.mdi.central.view;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import edu.cnu.mdi.central.model.Cloud;
import edu.cnu.mdi.central.model.Harmonic;
import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Orbital;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.central.model.RadialWave;
import edu.cnu.mdi.mdi3D.item3D.IsoSurface;

/**
 * What the orbital and slice views both show, and the time in it.
 *
 * <p>It is worked out on another thread. While one picture is being made only the latest wish is remembered, so a
 * drag never falls behind. Nothing is worked out while neither view can be seen.
 */
final class OrbitalScene {

    /** Points along each side of the cube. A moving one has fewer, to keep it smooth. */
    private static final int STILL = 128;
    private static final int MOVING = 64;
    private static final int SLICE = 240;
    /** How long one period takes to play, in seconds. */
    private static final double PERIOD = 4;

    /** Everything that a picture depends on. */
    private record Wish(RadialWave wave, int m, boolean lobes, RadialWave other, int otherM, Cloud.Plane plane,
            double share, double phase, boolean moves) {

        boolean sameState(Wish w) {
            return w != null && wave == w.wave && m == w.m && lobes == w.lobes && other == w.other && otherM == w.otherM;
        }

        Cloud cloud() {
            Harmonic harmonic = new Harmonic(wave.l(), m, lobes);
            return other == null ? new Cloud(wave, harmonic)
                    : new Cloud(wave, harmonic, other, new Harmonic(other.l(), otherM, lobes));
        }
    }

    /**
     * A picture.
     *
     * @param mesh  the surface, in a cube from -1 to 1
     * @param slice the wave in the plane chosen
     * @param edge  the absolute value of the wave on the surface
     * @param most  its largest absolute value anywhere
     * @param size  half the side of the cube
     * @param plane the plane of the slice
     */
    record Picture(IsoSurface.Mesh mesh, Cloud.Moment slice, float edge, float most, double size, Cloud.Plane plane) {
    }

    private final Workbench bench;
    private final List<Runnable> listeners = new ArrayList<>();
    private final List<java.util.function.BooleanSupplier> watchers = new ArrayList<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Orbitals");
        thread.setDaemon(true);
        return thread;
    });
    /** Not faster, because Java on a Mac slows to a crawl if it is asked to paint without a pause. */
    private final Timer clock = new Timer(33, e -> tick());
    /** Looks now and then whether a view that was covered can be seen again. */
    private final Timer waiting = new Timer(200, e -> refresh());

    private Cloud.Plane plane = Cloud.Plane.XZ;
    /** The time as a share of the period. */
    private double time;
    private long last;
    private RadialWave wave;
    private Level mixed;
    private RadialWave other;
    private Picture picture;
    private Wish shown;
    private Wish next;
    private boolean busy;

    // Only used on the worker.
    private Wish made;
    private Cloud cloud;
    private Cloud.Samples cube;
    private Cloud.Samples slice;

    OrbitalScene(Workbench bench) {
        this.bench = bench;
        bench.addListener(this::update);
        update();
    }

    /** Adds a view, with a way to ask whether it can be seen. */
    void addView(Runnable listener, java.util.function.BooleanSupplier seen) {
        listeners.add(listener);
        watchers.add(seen);
    }

    private void update() {
        if (bench.level() == null) {
            wave = null;
            other = null;
            mixed = null;
        } else {
            Level partner = bench.mixed();
            if (wave != bench.state() || partner != mixed) {
                wave = bench.state();
                mixed = partner;
                other = partner == null ? null : bench.wave(partner);
            }
        }
        if (!moves()) {
            stop();
            time = 0;
        }
        refresh();
        tell();
    }

    private void tell() {
        listeners.forEach(Runnable::run);
    }

    /** The picture to show, or null if there is no state. */
    Picture picture() {
        return wave == null ? null : picture;
    }

    /** Whether there is a mixture of two different energies. */
    boolean moves() {
        return other != null && !Radial.same(bench.level(), mixed);
    }

    boolean mixes() {
        return other != null;
    }

    /** How long it takes to come back to the start. */
    double period() {
        return moves() ? 2 * Math.PI * bench.potential().units().hbar() / Math.abs(mixed.energy() - bench.energy()) : 0;
    }

    double time() {
        return time;
    }

    void goTo(double share) {
        if (moves()) {
            time = share - Math.floor(share);
            refresh();
            tell();
        }
    }

    void rewind() {
        stop();
        time = 0;
        refresh();
        tell();
    }

    boolean playing() {
        return clock.isRunning();
    }

    void play() {
        if (moves()) {
            last = System.nanoTime();
            clock.start();
            tell();
        }
    }

    void stop() {
        if (clock.isRunning()) {
            clock.stop();
            tell();
        }
    }

    private void tick() {
        long now = System.nanoTime();
        // A long wait, as when the computer sleeps, should not be a jump.
        double passed = Math.min(0.2, (now - last) / 1e9);
        last = now;
        if (seen()) {
            goTo(time + passed / PERIOD);
        }
    }

    Cloud.Plane plane() {
        return plane;
    }

    void setPlane(Cloud.Plane next) {
        plane = next;
        refresh();
        tell();
    }

    private boolean seen() {
        return watchers.stream().anyMatch(java.util.function.BooleanSupplier::getAsBoolean);
    }

    /** Whether everything asked for has been drawn. */
    boolean settled() {
        return !busy && !waiting.isRunning();
    }

    /** Asks for a new picture if anything has changed. */
    private void refresh() {
        if (wave == null) {
            waiting.stop();
            return;
        }
        if (!seen()) {
            waiting.start();
            return;
        }
        waiting.stop();
        Orbital orbital = bench.orbital();
        double way = moves() && mixed.energy() < bench.energy() ? -1 : 1;
        Wish wish = new Wish(wave, orbital.m(), orbital.lobes(), other, other == null ? 0 : orbital.mix().m(), plane,
                orbital.share(), way * 2 * Math.PI * time, moves());
        if (wish.equals(shown)) {
            return;
        }
        shown = wish;
        next = wish;
        if (!busy) {
            begin();
        }
    }

    private void begin() {
        Wish wish = next;
        next = null;
        busy = true;
        worker.execute(() -> {
            Picture result = null;
            try {
                result = make(wish);
            } finally {
                Picture done = result;
                SwingUtilities.invokeLater(() -> {
                    if (done != null) {
                        picture = done;
                    }
                    busy = false;
                    if (next != null) {
                        begin();
                    }
                    tell();
                });
            }
        });
    }

    private Picture make(Wish wish) {
        if (!wish.sameState(made)) {
            cloud = wish.cloud();
            cube = cloud.cube(wish.moves() ? MOVING : STILL);
            slice = null;
        }
        if (slice == null || wish.plane() != made.plane()) {
            slice = cloud.slice(wish.plane(), SLICE);
        }
        made = wish;
        Cloud.Moment all = cube.at(wish.phase());
        float edge = all.edge(wish.share());
        float most = 0;
        for (float v : all.size()) {
            most = Math.max(most, v);
        }
        int n = all.nx();
        float step = 2f / (n - 1);
        IsoSurface.Mesh mesh = IsoSurface.find(all.size(), n, n, n, new float[] { -1, -1, -1 },
                new float[] { step, step, step }, edge, (from, to, share, rgb) -> PhaseColor.of(
                        all.re()[from] * (1 - share) + all.re()[to] * share,
                        all.im()[from] * (1 - share) + all.im()[to] * share, rgb));
        return new Picture(mesh, slice.at(wish.phase()), edge, most, cloud.size(), wish.plane());
    }

    void shutDown() {
        clock.stop();
        waiting.stop();
        worker.shutdownNow();
    }
}
