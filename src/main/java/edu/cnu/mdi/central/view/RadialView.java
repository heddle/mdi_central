package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;

import edu.cnu.mdi.dialog.FileDialogs;
import edu.cnu.mdi.dialog.FileType;
import edu.cnu.mdi.central.model.Study;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/** The main view: a central potential to change, with its levels and the radial wave at one energy. */
public final class RadialView extends BaseView {

    private static final long serialVersionUID = 1L;
    private static final String PURPOSE = "central";
    private static final FileType FILES = FileType.of("Potentials (*.json)", "json");

    private final transient Workbench bench = new Workbench(Study.lab(1));
    private final PlotStack plots;
    private final EditPanel controls;
    private final JLabel title = new JLabel(" ");
    private final JTextArea notes = new JTextArea(3, 20);
    private LevelsView levelsView;
    private AveragesView averagesView;
    private OrbitalScene scene;
    private OrbitalView orbitalView;
    private SliceView sliceView;
    private CrossView crossView;
    private BeamView beamView;

    public RadialView() {
        super(PropertyUtils.TITLE, "Potential and Radial Wave",
                PropertyUtils.WIDTH, 900,
                PropertyUtils.HEIGHT, 760,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, true);
        plots = new PlotStack(bench);
        controls = new EditPanel(bench);

        JScrollPane side = new JScrollPane(controls, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        side.setBorder(BorderFactory.createEmptyBorder());
        side.setPreferredSize(new Dimension(controls.getPreferredSize().width
                + side.getVerticalScrollBar().getPreferredSize().width, 200));

        title.setFont(title.getFont().deriveFont(Font.BOLD));
        notes.setEditable(false);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        notes.setOpaque(false);
        notes.setFont(title.getFont().deriveFont(Font.PLAIN));
        JPanel north = new JPanel(new BorderLayout(8, 0));
        north.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
        north.add(title, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        JScrollPane text = new JScrollPane(notes, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        text.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));

        add(north, BorderLayout.NORTH);
        add(side, BorderLayout.WEST);
        add(plots, BorderLayout.CENTER);
        add(text, BorderLayout.SOUTH);
        for (WavePlot plot : List.of(plots.energies, plots.wave, plots.below)) {
            addViewPopupTrigger(plot);
        }
        bench.addListener(this::update);
        bindKeys();
        update();
    }

    private void bindKeys() {
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_Z, mask), "undo", bench::undo);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_Z, mask | InputEvent.SHIFT_DOWN_MASK), "redo", bench::redo);
    }

    private void bind(KeyStroke key, String name, Runnable action) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
        getRootPane().getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void update() {
        plots.update();
        controls.update();
        Study study = bench.study();
        title.setText(study.title().isEmpty() ? " " : study.title());
        if (!notes.getText().equals(study.notes())) {
            notes.setText(study.notes());
            notes.setCaretPosition(0);
        }
    }

    Workbench bench() {
        return bench;
    }

    PlotStack plots() {
        return plots;
    }

    EditPanel controls() {
        return controls;
    }

    /** The view of all the levels. It follows this one. */
    public LevelsView createLevelsView() {
        levelsView = new LevelsView(bench);
        return levelsView;
    }

    /** The view of averages. It follows this one. */
    public AveragesView createAveragesView() {
        averagesView = new AveragesView(bench);
        return averagesView;
    }

    /** The state in three dimensions. It follows this view. */
    public OrbitalView createOrbitalView() {
        orbitalView = new OrbitalView(bench, scene());
        return orbitalView;
    }

    /** A slice through the same state. */
    public SliceView createSliceView() {
        sliceView = new SliceView(bench, scene());
        return sliceView;
    }

    /** Cross sections and phase shifts. It follows this view. */
    public CrossView createCrossView() {
        crossView = new CrossView(bench);
        return crossView;
    }

    /** The wave of a beam. It follows this view. */
    public BeamView createBeamView() {
        beamView = new BeamView(bench);
        return beamView;
    }

    OrbitalScene scene() {
        if (scene == null) {
            scene = new OrbitalScene(bench);
        }
        return scene;
    }

    /** Opens a study and brings up the views that go with it. */
    void open(String name, Study study) {
        bench.open(name, study);
        plots.placeBoxesAfresh();
        if (crossView != null) {
            crossView.placeBoxesAfresh();
        }
        if (scene != null) {
            scene.rewind();
        }
        for (BaseView view : study.scatter() != null ? new BaseView[] { crossView, beamView }
                : study.orbital() != null ? new BaseView[] { orbitalView, sliceView }
                : new BaseView[] { levelsView, averagesView }) {
            if (view != null) {
                view.setVisible(true);
                view.toFront();
            }
        }
    }

    public JMenu labsMenu() {
        JMenu menu = new JMenu("Labs");
        for (int i = 1; i <= Study.LABS; i++) {
            Study lab = Study.lab(i);
            JMenuItem item = new JMenuItem(i + ". " + lab.title());
            item.addActionListener(e -> open("Open Lab", lab));
            menu.add(item);
        }
        return menu;
    }

    public List<JMenuItem> fileItems() {
        JMenuItem open = new JMenuItem("Open Potential...");
        open.addActionListener(e -> chooseAndOpen());
        JMenuItem save = new JMenuItem("Save Potential...");
        save.addActionListener(e -> chooseAndSave());
        if (!GraphicsEnvironment.isHeadless()) {
            // MDI already uses the shortcut with S alone to save the layout.
            int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
            open.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, mask));
            save.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, mask | InputEvent.SHIFT_DOWN_MASK));
        }
        return List.of(open, save);
    }

    private void chooseAndOpen() {
        Optional<Path> file = FileDialogs.openFile(this, PURPOSE, "Open Potential", FILES);
        file.ifPresent(path -> {
            try {
                open("Open Potential", Study.read(path));
            } catch (IOException e) {
                complain("Could not open " + path.getFileName(), e);
            }
        });
    }

    private void chooseAndSave() {
        Optional<Path> file = FileDialogs.saveFile(this, PURPOSE, "Save Potential", "potential.json", FILES);
        file.ifPresent(path -> {
            try {
                bench.study().write(path);
            } catch (IOException e) {
                complain("Could not save " + path.getFileName(), e);
            }
        });
    }

    private void complain(String what, IOException why) {
        JOptionPane.showMessageDialog(this, what + ".\n" + why.getMessage(), "MDI Central Potentials",
                JOptionPane.ERROR_MESSAGE);
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new RadialViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return plots;
    }

    @Override
    public void prepareForExit() {
        plots.shutDown();
        if (scene != null) {
            scene.shutDown();
        }
        super.prepareForExit();
    }
}
