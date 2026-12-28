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

    public static void main(String[] args) {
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
                }
            }
        });
        Workbench bench = view.bench();
        for (int i = 1; i <= Study.LABS; i++) {
            Study lab = Study.lab(i);
            edt(() -> view.open("Open Lab", lab));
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
        for (Info info : new Info[] { new RadialViewInfo(), new LevelsViewInfo(), new AveragesViewInfo() }) {
            check(info.getAsHTML().length() > 500, "information");
        }
        edt(() -> view.open("Open Lab", Study.lab(8)));
        edt(() -> bench.edit("Change", v -> v.with(0, 1.0)));
        screenshot("unbound");
        edt(() -> view.open("Open Lab", Study.lab(3)));
        edt(() -> app.setSize(1024, 640));
        settle();
        screenshot("small");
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
