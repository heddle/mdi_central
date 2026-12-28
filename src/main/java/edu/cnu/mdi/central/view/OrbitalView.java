package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

import edu.cnu.mdi.central.model.Harmonic;
import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Orbital;
import edu.cnu.mdi.central.model.Units;
import edu.cnu.mdi.mdi3D.item3D.LabelSet3D;
import edu.cnu.mdi.mdi3D.item3D.Line3D;
import edu.cnu.mdi.mdi3D.item3D.Surface3D;
import edu.cnu.mdi.mdi3D.panel.Panel3D;
import edu.cnu.mdi.mdi3D.view3D.PlainView3D;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;

/** The state in three dimensions, as a surface that holds a chosen share of the chance. */
public final class OrbitalView extends PlainView3D {

    private static final long serialVersionUID = 1L;
    private static final int TICKS = 1000;
    /** Half the length of the axes, in a scene where the cube goes from -1 to 1. */
    private static final float AXIS = 0.85f;

    private final transient Workbench bench;
    private final transient OrbitalScene scene;
    final JComboBox<String> kind = new JComboBox<>(new String[] { "Lobes", "Definite m" });
    final JComboBox<String> state = new JComboBox<>();
    final JSlider share = new JSlider((int) (100 * Orbital.LEAST_SHARE), (int) (100 * Orbital.MOST_SHARE));
    private final JLabel shareName = new JLabel();
    final JCheckBox cut = new JCheckBox("Cut open");
    final JComboBox<String> mix = new JComboBox<>();
    final JComboBox<String> mixState = new JComboBox<>();
    final JButton play = new JButton("Play");
    final JSlider time = new JSlider(0, TICKS);
    final JLabel message = new JLabel(" ");
    /** The levels in the list to mix in, after the first line of it. */
    private transient List<Level> others = List.of();
    private boolean loading;

    OrbitalView(Workbench bench, OrbitalScene scene) {
        super(PropertyUtils.TITLE, "Orbital",
                PropertyUtils.WIDTH, 520,
                PropertyUtils.HEIGHT, 520,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.ANGLE_X, 0f,
                PropertyUtils.ANGLE_Y, 0f,
                PropertyUtils.ANGLE_Z, 0f,
                PropertyUtils.DIST_X, 0f,
                PropertyUtils.DIST_Y, 0f,
                PropertyUtils.DIST_Z, -2.4f,
                PropertyUtils.VISIBLE, true);
        this.bench = bench;
        this.scene = scene;
        add(controls(), BorderLayout.NORTH);
        message.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
        add(message, BorderLayout.SOUTH);

        kind.setToolTipText("Real states with lobes, or states that go around with a definite m");
        cut.setToolTipText("Takes away the front half, to show what is inside");
        mix.setToolTipText("Adds an equal part of a second state");
        kind.addActionListener(e -> change(o -> o.withLobes(kind.getSelectedIndex() == 0)));
        state.addActionListener(e -> change(o -> o.withM(state.getSelectedIndex() - bench.l())));
        share.addChangeListener(e -> change(o -> o.withShare(share.getValue() / 100.0)));
        cut.addActionListener(e -> change(o -> o.withCut(cut.isSelected())));
        mix.addActionListener(e -> change(o -> {
            int i = mix.getSelectedIndex() - 1;
            return o.withMix(i < 0 ? null : new Orbital.Mix(others.get(i).l(), others.get(i).nodes(), 0,
                    others.get(i).twoJ()));
        }));
        mixState.addActionListener(e -> change(o -> o.withMix(new Orbital.Mix(o.mix().l(), o.mix().nodes(),
                mixState.getSelectedIndex() - o.mix().l(), o.mix().twoJ()))));
        play.addActionListener(e -> {
            if (scene.playing()) {
                scene.stop();
            } else {
                scene.play();
            }
        });
        time.addChangeListener(e -> {
            if (!loading) {
                scene.stop();
                // The end of the slider is the start of the next period, which looks the same.
                scene.goTo(Math.min(time.getValue(), TICKS - 0.001) / TICKS);
            }
        });
        scene.addView(this::update, () -> Sight.of(this));
        update();
    }

    private JPanel controls() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        put(panel, 0, 0, kind, 0);
        put(panel, 1, 0, state, 0);
        put(panel, 2, 0, shareName, 0);
        put(panel, 3, 0, share, 1);
        put(panel, 4, 0, cut, 0);
        put(panel, 0, 1, mix, 0);
        put(panel, 1, 1, mixState, 0);
        put(panel, 2, 1, play, 0);
        put(panel, 3, 1, time, 1);
        // Neither may grow and shrink with what is in it.
        for (JComboBox<?> box : List.of(kind, state, mix, mixState)) {
            box.setPreferredSize(new Dimension(118, box.getPreferredSize().height));
        }
        for (JSlider slider : List.of(share, time)) {
            slider.setPreferredSize(new Dimension(80, slider.getPreferredSize().height));
        }
        shareName.setText("Holds 88%");
        shareName.setPreferredSize(shareName.getPreferredSize());
        return panel;
    }

    private static void put(JPanel panel, int x, int y, JComponent component, double weight) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.weightx = weight;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(1, 3, 1, 3);
        panel.add(component, c);
    }

    private void change(java.util.function.UnaryOperator<Orbital> how) {
        if (!loading) {
            bench.show(how.apply(bench.orbital()));
        }
    }

    private static void fill(JComboBox<String> box, List<String> names, int chosen) {
        boolean same = names.size() == box.getItemCount();
        for (int i = 0; same && i < names.size(); i++) {
            same = names.get(i).equals(box.getItemAt(i));
        }
        if (!same) {
            box.removeAllItems();
            names.forEach(box::addItem);
        }
        box.setSelectedIndex(chosen);
    }

    private static List<String> names(int l, boolean lobes) {
        List<String> names = new ArrayList<>();
        for (int m = -l; m <= l; m++) {
            names.add(Harmonic.name(l, m, lobes));
        }
        return names;
    }

    private void update() {
        loading = true;
        try {
            Orbital o = bench.orbital();
            Level level = bench.level();
            Units units = bench.potential().units();
            kind.setSelectedIndex(o.lobes() ? 0 : 1);
            fill(state, names(bench.l(), o.lobes()), o.m() + bench.l());
            shareName.setText("Holds " + Math.round(100 * o.share()) + "%");
            if (!share.getValueIsAdjusting()) {
                share.setValue((int) Math.round(100 * o.share()));
            }
            cut.setSelected(o.cut());

            others = bench.levels().stream().filter(v -> v != level).toList();
            List<String> list = new ArrayList<>(List.of("Mix with\u2026"));
            others.forEach(v -> list.add("+ " + v.name(units)));
            Level mixed = bench.mixed();
            fill(mix, list, mixed == null ? 0 : others.indexOf(mixed) + 1);
            if (mixed == null) {
                fill(mixState, List.of(" "), 0);
            } else {
                fill(mixState, names(mixed.l(), o.lobes()), o.mix().m() + mixed.l());
            }
            mix.setEnabled(level != null);
            mixState.setEnabled(mixed != null && mixed.l() > 0);
            state.setEnabled(level != null && level.l() > 0);
            play.setEnabled(scene.moves());
            play.setText(scene.playing() ? "Stop" : "Play");
            time.setEnabled(scene.moves());
            if (!time.getValueIsAdjusting()) {
                time.setValue((int) Math.round(TICKS * scene.time()));
            }
            message.setText(text(units));
            ((Scene) _panel3D).show(scene.picture(), o.cut());
        } finally {
            loading = false;
        }
    }

    private String text(Units units) {
        if (bench.level() == null) {
            return "Not a level, so there is no orbital.";
        }
        String unit = units.time().isEmpty() ? "" : " " + units.time();
        if (scene.moves()) {
            return "t = " + Scale.number(scene.time() * scene.period()) + unit + " of a period of "
                    + Scale.number(scene.period()) + unit;
        }
        if (scene.mixes()) {
            return "Both have the same energy, so nothing moves.";
        }
        OrbitalScene.Picture picture = scene.picture();
        return picture == null ? " " : "Each axis reaches out to " + Scale.number(AXIS * picture.size())
                + (units.length().isEmpty() ? "" : " " + units.length()) + ".";
    }

    @Override
    protected Panel3D make3DPanel(float angleX, float angleY, float angleZ, float xDist, float yDist, float zDist) {
        Scene panel = new Scene(angleX, angleY, angleZ, xDist, yDist, zDist);
        panel.setNavigationStepFromExtent(2);
        // From the front, a little to the side and above, with z up. The panel's own angles are taken in another order.
        panel.rotateZ(-25);
        panel.rotateX(-72);
        return panel;
    }

    /** The surface with its axes. */
    private static final class Scene extends Panel3D {

        private static final long serialVersionUID = 1L;
        private static final Color GRAY = new Color(0x718096);

        // Not given values here, because the panel may ask for its items before this would run.
        private transient Surface3D surface;
        private transient OrbitalScene.Picture picture;
        private boolean cut;

        Scene(float angleX, float angleY, float angleZ, float xDist, float yDist, float zDist) {
            super(angleX, angleY, angleZ, xDist, yDist, zDist, 1, 1, 1, false);
        }

        @Override
        public void createInitialItems() {
            surface = new Surface3D(this, null);
            addItem(surface);
            addItem(new Line3D(this, -AXIS, 0, 0, AXIS, 0, 0, GRAY, 1.5f));
            addItem(new Line3D(this, 0, -AXIS, 0, 0, AXIS, 0, GRAY, 1.5f));
            addItem(new Line3D(this, 0, 0, -AXIS, 0, 0, AXIS, GRAY, 1.5f));
            float end = AXIS * 1.03f;
            LabelSet3D labels = new LabelSet3D(this, new float[] { end, 0, 0, 0, end, 0, 0, 0, end },
                    new String[] { "x", "y", "z" });
            labels.setTextColor(new Color(0x2d3748));
            labels.setFont(edu.cnu.mdi.ui.fonts.Fonts.mediumFont);
            addItem(labels);
            apply();
        }

        void show(OrbitalScene.Picture next, boolean open) {
            if (next != picture || open != cut) {
                picture = next;
                cut = open;
                apply();
                softRefresh();
            }
        }

        private void apply() {
            if (surface != null) {
                surface.setMesh(picture == null ? null : picture.mesh());
                // Keeps the back half, so that the x-z plane is what shows.
                surface.setCut(cut ? new double[] { 0, 1, 0, 0 } : null);
            }
        }
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new OrbitalViewInfo();
    }
}
