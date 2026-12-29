package edu.cnu.mdi.central.view;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.central.CentralApp;
import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Units;
import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Study;
import edu.cnu.mdi.desktop.Desktop;
import edu.cnu.mdi.util.PropertyUtils;

/** Explicit desktop check; needs a display. Uses mouse events and saves screenshots in target/. */
public final class DesktopSmoke {

    private static CentralApp app;
    private static RadialView view;
    private static LevelsView levels;
    private static AveragesView averages;
    private static OrbitalView orbital;
    private static SliceView slice;
    private static CrossView cross;
    private static BeamView beam;

    public static void main(String[] args) {
        // Draw in memory and send each picture to the screen once. When a Mac is slow to show pictures, waiting for it
        // at every step of a drawing makes this take minutes. This has to be set before anything uses Swing.
        System.setProperty("swing.volatileImageBufferEnabled", "false");
        System.setProperty("swing.bufferPerWindow", "false");
        // The window toolkit can keep the process alive, so always exit explicitly.
        try {
            run();
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.out.println("Desktop smoke passed; screenshots are in target/.");
        System.exit(0);
    }

    private static void run() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            app = new CentralApp(PropertyUtils.TITLE, "MDI Central Potentials smoke test", PropertyUtils.FRACTION, 0.85);
            app.setVisible(true);
            for (JInternalFrame frame : Desktop.getInstance().getAllFrames()) {
                if (frame instanceof RadialView found) {
                    view = found;
                } else if (frame instanceof LevelsView found) {
                    levels = found;
                } else if (frame instanceof AveragesView found) {
                    averages = found;
                } else if (frame instanceof OrbitalView found) {
                    orbital = found;
                } else if (frame instanceof SliceView found) {
                    slice = found;
                } else if (frame instanceof CrossView found) {
                    cross = found;
                } else if (frame instanceof BeamView found) {
                    beam = found;
                }
            }
        });
        Workbench bench = view.bench();
        for (int i = 1; i <= Study.LABS; i++) {
            Study lab = Study.lab(i);
            edt(() -> view.open("Open Lab", lab));
            if (lab.orbital() != null) {
                drawn();
                check(view.scene().picture().mesh().triangleCount() > 1000, "a surface in lab " + i);
            }
            if (lab.scatter() != null) {
                worked();
            }
            screenshot("lab-" + i);
            check(averages.rows.getRowCount() > 0 == (bench.level() != null), "averages of lab " + i);
        }
        edt(() -> {
            java.awt.Rectangle a = view.plots().energies.getActiveBounds();
            for (WavePlot plot : new WavePlot[] { view.plots().wave, view.plots().below }) {
                check(plot.getActiveBounds().x == a.x && plot.getActiveBounds().width == a.width, "plots in line");
            }
        });

        // Click a level, drag the energy and move a slider.
        edt(() -> bench.open("Open Lab", Study.lab(4)));
        settle();
        Level target = bench.levels().get(4);
        Point place = levels.levels.place(target);
        press(levels.levels, place.x, place.y);
        check(bench.level() == target, "clicked " + target + ", got " + bench.level());
        check(levels.shared.getText().contains("9 states"), levels.shared.getText());
        edt(() -> levels.even.doClick());
        place = levels.levels.place(bench.levels().get(0));
        press(levels.levels, place.x, place.y);
        check(bench.level() == bench.levels().get(0), "clicked the lowest");
        edt(() -> bench.select(target));
        screenshot("even");
        edt(() -> levels.even.doClick());

        edt(() -> bench.open("Open Lab", Study.lab(5)));
        settle();
        EnergyPlot plot = view.plots().energies;
        double before = bench.energy();
        int x = plot.getActiveBounds().x + 200;
        drag(plot, x, (int) Math.round(plot.screenY(before)), 0, -30);
        check(bench.level() == null && bench.energy() > before + 0.5, "the energy rose to " + bench.energy());
        press(plot, x, (int) Math.round(plot.screenY(bench.levels(1).get(1).energy())));
        check(bench.level() == bench.levels(1).get(1), "clicked a level in the plot");
        edt(() -> view.controls().numbers[0].setText("nonsense"));
        edt(() -> view.controls().numbers[0].postActionEvent());
        check(view.controls().problem.getText().contains("not a number"), "a reason is given");
        for (Info info : new Info[] { new RadialViewInfo(), new LevelsViewInfo(), new AveragesViewInfo(),
                new OrbitalViewInfo(), new SliceViewInfo(), new CrossViewInfo(), new BeamViewInfo() }) {
            check(info.getAsHTML().length() > 500, "information");
        }
        // A nucleus with spin: click one of a pair, change j, and turn the force off with the slider.
        edt(() -> view.open("Open Lab", Study.lab(27)));
        settle();
        check(levels.shells.isSelected() && levels.compared.getText().contains("rms"), levels.compared.getText());
        Level split = bench.levels().stream().filter(v -> v.is(3, 5, 0)).findFirst().orElseThrow();
        place = levels.levels.place(split);
        press(levels.levels, place.x, place.y);
        check(bench.level() == split, "clicked " + split + ", got " + bench.level());
        edt(() -> view.controls().spin.setSelectedIndex(0));
        check(bench.level().is(3, 7, 0), "changed j, got " + bench.level());
        edt(() -> view.controls().turn.setSelectedIndex(4));
        check(bench.twoJ() == 9, "the same way round");
        edt(() -> view.controls().sliders[3].setValue(0));
        check(bench.potential().values().get(3) == 0, "no spin-orbit force");
        screenshot("no-spin");
        edt(() -> view.controls().sliders[3].setValue(view.controls().sliders[3].getMaximum() / 2));
        check(bench.potential().values().get(3) > 1, "the force is back");
        edt(() -> view.controls().units.setSelectedItem(Units.HADRON));
        check(bench.potential().kind() == Kind.QUARKS && view.controls().kind.getItemCount() == 1, "quarks");
        check(bench.measured().isEmpty() && !bench.levels().isEmpty(), "nothing measured to compare with");
        screenshot("quarks");
        edt(() -> view.controls().units.setSelectedItem(Units.ATOMIC));
        check(bench.potential().kind() == Kind.COULOMB && view.controls().kind.getItemCount() == 6, "atoms");
        edt(() -> view.open("Open Lab", Study.lab(8)));
        edt(() -> bench.edit("Change", v -> v.with(0, 1.0)));
        screenshot("unbound");
        edt(() -> view.open("Open Lab", Study.lab(3)));
        checkOrbitals();
        checkScattering();
        edt(() -> view.open("Open Lab", Study.lab(3)));
        edt(() -> app.setSize(1024, 640));
        settle();
        screenshot("small");
    }

    private static void checkOrbitals() throws Exception {
        Workbench bench = view.bench();
        OrbitalScene scene = view.scene();
        // Covered, so nothing is worked out until it is seen.
        check(!scene.settled() || !Sight.of(orbital), "covered");
        edt(() -> view.open("Open Lab", Study.lab(14)));
        drawn();
        OrbitalScene.Picture start = scene.picture();
        edt(() -> orbital.play.doClick());
        int pictures = 0;
        OrbitalScene.Picture last = start;
        long begin = System.nanoTime();
        while (System.nanoTime() - begin < 2_500_000_000L) {
            OrbitalScene.Picture[] now = new OrbitalScene.Picture[1];
            edt(() -> now[0] = scene.picture());
            pictures += now[0] != last ? 1 : 0;
            last = now[0];
            Thread.sleep(4);
        }
        edt(() -> orbital.play.doClick());
        System.out.println("Pictures a second while playing: " + pictures / 2.5);
        // How fast depends on what else the computer is doing, so only that it moves is checked.
        check(pictures > 3, "it moves, with " + pictures + " pictures");
        check(!scene.playing() && scene.time() > 0.1, "stopped at " + scene.time());
        edt(() -> orbital.time.setValue(500));
        drawn();
        screenshot("half-way");
        dragTurns();
        edt(() -> orbital.kind.setSelectedIndex(1));
        edt(() -> orbital.mixState.setSelectedIndex(2));
        check(bench.orbital().mix().m() == 1 && !bench.orbital().lobes(), "definite m " + bench.orbital());
        edt(() -> slice.plane.setSelectedItem(edu.cnu.mdi.central.model.Cloud.Plane.XY));
        drawn();
        screenshot("x-y");
        edt(() -> orbital.mix.setSelectedIndex(0));
        check(bench.mixed() == null && !orbital.play.isEnabled(), "nothing to play");
        edt(() -> bench.tryEnergy(-5));
        settle();
        check(scene.picture() == null && orbital.message.getText().contains("Not a level"), "no orbital for a trial");
        screenshot("no-orbital");
        edt(() -> slice.plane.setSelectedItem(edu.cnu.mdi.central.model.Cloud.Plane.XZ));
    }

    /** Dragging the picture must turn it. */
    private static void dragTurns() throws Exception {
        Component gl = orbital.getImageComponent();
        BufferedImage before = picture(gl);
        drag(gl, gl.getWidth() / 2, gl.getHeight() / 2, 80, 20);
        settle();
        check(different(before, picture(gl)) > 1000, "the drag turned it");
    }

    private static BufferedImage picture(Component part) throws Exception {
        BufferedImage image = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_RGB);
        edt(() -> {
            Graphics2D g = image.createGraphics();
            part.paint(g);
            g.dispose();
        });
        return image;
    }

    private static int different(BufferedImage a, BufferedImage b) {
        int count = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                count += a.getRGB(x, y) != b.getRGB(x, y) ? 1 : 0;
            }
        }
        return count;
    }

    private static void checkScattering() throws Exception {
        Workbench bench = view.bench();
        // A hard ball has a classical cross section to compare with, and a soft well does not.
        edt(() -> view.open("Open Lab", Study.lab(18)));
        worked();
        check(cross.energies.names().size() == 3, "classical too: " + cross.energies.names());
        screenshot("classical");
        edt(() -> cross.curve.setSelectedItem(edu.cnu.mdi.central.model.Scatter.Curve.LOG));
        check(cross.energies.names().size() == 3, "classical on a log scale");
        screenshot("classical-log");
        edt(() -> view.controls().kind.setSelectedItem(Kind.WOODS_SAXON));
        worked();
        check(cross.energies.names().size() == 2, "not for a soft edge: " + cross.energies.names());
        edt(() -> view.open("Open Lab", Study.lab(19)));
        worked();
        // Click on an energy, then drag there from the main view.
        press(cross.energies, (int) cross.energies.screenX(2), cross.energies.getActiveBounds().y + 40);
        check(Math.abs(bench.energy() - 2) < 0.02, "clicked energy 2, got " + bench.energy());
        EnergyPlot plot = view.plots().energies;
        int x = plot.getActiveBounds().x + 200;
        drag(plot, x, (int) Math.round(plot.screenY(2)), 0, (int) Math.round(plot.screenY(1) - plot.screenY(2)));
        check(Math.abs(bench.energy() - 1) < 0.2, "dragged to 1, got " + bench.energy());
        for (edu.cnu.mdi.central.model.Scatter.Curve curve : edu.cnu.mdi.central.model.Scatter.Curve.values()) {
            edt(() -> cross.curve.setSelectedItem(curve));
            check(!cross.energies.traces().isEmpty(), "a curve for " + curve);
            screenshot("curve-" + curve.name().toLowerCase());
        }
        edt(() -> cross.born.doClick());
        check(cross.angles.traces().size() == 2, "Born too");
        edt(() -> cross.top.setText("8"));
        edt(() -> cross.top.postActionEvent());
        worked();
        check(bench.topEnergy() == 8, "up to 8");
        edt(() -> cross.top.setText("lots"));
        edt(() -> cross.top.postActionEvent());
        check(cross.top.getText().equals("8"), "nonsense is refused");
        BufferedImage before = picture(beam.getImageComponent());
        edt(() -> beam.play.doClick());
        for (int i = 0; i < 100 && beam.phase() < 1.6; i++) {
            Thread.sleep(50);
        }
        edt(() -> beam.play.doClick());
        check(beam.phase() > 1.5, "the waves moved by " + beam.phase());
        check(different(before, picture(beam.getImageComponent())) > 5000, "the picture moved");
        edt(() -> beam.show.setSelectedItem(edu.cnu.mdi.central.model.Scatter.Show.SCATTERED));
        screenshot("scattered");
        edt(() -> beam.show.setSelectedItem(edu.cnu.mdi.central.model.Scatter.Show.CHANCE));
        check(!beam.play.isEnabled(), "the chance does not move");
        screenshot("chance");
        checkBeamPlot();
        edt(() -> bench.tryEnergy(-1));
        screenshot("no-beam");
        check(cross.angles.traces().isEmpty() && cross.numbers.getText().contains("Click"), "no beam");
        edt(() -> view.controls().kind.setSelectedItem(edu.cnu.mdi.central.model.Kind.BOX));
        check(cross.numbers.getText().contains("Nothing gets out"), cross.numbers.getText());
        screenshot("no-way-out");
    }

    /** Reads the picture with the mouse, and zooms it with the wheel. */
    private static void checkBeamPlot() throws Exception {
        BeamPlot plot = beam.plot;
        edt(() -> {
            java.awt.Rectangle frame = plot.getActiveBounds();
            check(Math.abs(frame.width - frame.height) <= 1, "the beam is drawn to scale");
            int x = frame.x + 3 * frame.width / 4;
            int y = (int) frame.getCenterY();
            plot.dispatchEvent(new MouseEvent(plot, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
            check(beam.reading.getText().startsWith("z ") && beam.reading.getText().contains("|\u03c8|\u00b2"),
                    "reading " + beam.reading.getText());
            double all = plot.getWorld().width;
            wheel(plot, -3);
            check(plot.getWorld().width < 0.9 * all, "zoomed in");
            check(Math.abs(plot.getWorld().getCenterX()) < 1e-9 * all, "about the center");
            wheel(plot, 50);
            check(Math.abs(plot.getWorld().width - all) < 1e-9 * all, "and no further out than before");
            plot.dispatchEvent(new MouseEvent(plot, MouseEvent.MOUSE_EXITED, 0, 0, -1, y, 0, false));
            check(beam.reading.getText().isBlank(), "nothing to read");
        });
    }

    private static void wheel(java.awt.Component plot, int turns) {
        plot.dispatchEvent(new java.awt.event.MouseWheelEvent(plot, MouseEvent.MOUSE_WHEEL, 0, 0, 100, 100, 0, false,
                java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, turns));
    }

    /** Waits for the curves and the wave. */
    private static void worked() throws Exception {
        for (int i = 0; i < 200; i++) {
            boolean[] done = new boolean[1];
            edt(() -> done[0] = cross.worker.settled() && beam.worker.settled());
            if (done[0]) {
                return;
            }
            Thread.sleep(25);
        }
        throw new IllegalStateException("Failed: the scattering was not worked out");
    }

    /** Waits for the surface. */
    private static void drawn() throws Exception {
        for (int i = 0; i < 200; i++) {
            boolean[] done = new boolean[1];
            edt(() -> done[0] = view.scene().settled() && view.scene().picture() != null);
            if (done[0]) {
                return;
            }
            Thread.sleep(25);
        }
        throw new IllegalStateException("Failed: the orbital was not drawn");
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("Failed: " + what);
        }
    }

    private static void edt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void settle() throws Exception {
        Thread.sleep(250);
        edt(() -> Toolkit.getDefaultToolkit().sync());
    }

    private static void drag(Component on, int x, int y, int dx, int dy) throws Exception {
        edt(() -> {
            send(on, MouseEvent.MOUSE_PRESSED, x, y);
            for (int i = 1; i <= 4; i++) {
                send(on, MouseEvent.MOUSE_DRAGGED, x + dx * i / 4, y + dy * i / 4);
            }
            send(on, MouseEvent.MOUSE_RELEASED, x + dx, y + dy);
        });
    }

    private static void press(Component on, int x, int y) throws Exception {
        drag(on, x, y, 0, 0);
    }

    private static void send(Component on, int id, int x, int y) {
        on.dispatchEvent(new MouseEvent(on, id, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false,
                id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1));
    }

    private static void screenshot(String name) throws Exception {
        settle();
        edt(() -> {
            Container content = app.getRootPane();
            BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            content.paint(g);
            g.dispose();
            try {
                ImageIO.write(image, "png", new File("target/" + name + ".png"));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }
}
