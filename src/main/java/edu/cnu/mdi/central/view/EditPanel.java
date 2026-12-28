package edu.cnu.mdi.central.view;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.function.UnaryOperator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.Scrollable;

import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.central.model.Units;

/** The controls beside the plots: the potential in numbers, the angular momentum and the energy. */
final class EditPanel extends JPanel implements Scrollable {

    private static final long serialVersionUID = 1L;
    private static final int TICKS = 1000;
    private static final int MOST_NUMBERS = 4;
    /** A slider goes from the usual value over this to the usual value times this. */
    private static final double SLIDE = 25;

    private final transient Workbench bench;
    final JComboBox<Units> units = new JComboBox<>(Units.values());
    final JTextField mass = new JTextField(6);
    final JComboBox<Kind> kind = new JComboBox<>();
    private final JLabel formula = new JLabel();
    final javax.swing.JCheckBox repels = new javax.swing.JCheckBox("Pushes away");
    private final JPanel[] rows = new JPanel[MOST_NUMBERS];
    private final JLabel[] names = new JLabel[MOST_NUMBERS];
    final JTextField[] numbers = new JTextField[MOST_NUMBERS];
    final JSlider[] sliders = new JSlider[MOST_NUMBERS];
    final JComboBox<String> turn = new JComboBox<>();
    final JComboBox<String> spin = new JComboBox<>();
    private final JPanel spinRow = pair(new JLabel("j, with spin"), spin);
    final JTextField energy = new JTextField(8);
    private final JLabel energyUnits = new JLabel();
    final JButton lower = new JButton("\u25bc Lower");
    final JButton higher = new JButton("\u25b2 Higher");
    final JButton nearest = new JButton("Nearest level");
    final JLabel state = new JLabel(" ");
    final JLabel count = new JLabel(" ");
    final JComboBox<String> below = new JComboBox<>(new String[] { "Wave R", "Chance u\u00b2" });
    final JButton undo = new JButton("Undo");
    final JButton redo = new JButton("Redo");
    final JLabel problem = new JLabel(" ");
    private int row;
    private boolean loading;

    EditPanel(Workbench bench) {
        super(new GridBagLayout());
        this.bench = bench;
        setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        for (int l = 0; l <= Radial.MOST_L; l++) {
            turn.addItem(l + " (" + Level.letter(l) + ")");
        }
        put(pair(new JLabel("Units"), units));
        put(pair(new JLabel("Mass"), mass));
        put(heading("Potential"));
        put(kind);
        put(formula);
        put(repels);
        for (int i = 0; i < MOST_NUMBERS; i++) {
            int which = i;
            names[i] = new JLabel();
            numbers[i] = new JTextField(6);
            sliders[i] = new JSlider(0, TICKS);
            rows[i] = new JPanel(new java.awt.BorderLayout());
            rows[i].add(pair(names[i], numbers[i]), java.awt.BorderLayout.NORTH);
            rows[i].add(sliders[i], java.awt.BorderLayout.SOUTH);
            put(rows[i]);
            commit(numbers[i], () -> {
                double value = Scale.parse(numbers[which].getText());
                edit("Change Potential", v -> v.with(which, value));
            });
            sliders[i].addChangeListener(e -> slide(which));
        }
        put(heading("Angular momentum"));
        put(pair(new JLabel("\u2113"), turn));
        put(spinRow);
        put(heading("Energy"));
        put(pair(energy, energyUnits));
        put(pair(lower, higher));
        put(nearest);
        put(state);
        put(count);
        put(pair(new JLabel("Bottom plot"), below));
        put(pair(undo, redo));
        problem.setForeground(new java.awt.Color(0xc53030));
        put(problem);
        GridBagConstraints rest = new GridBagConstraints();
        rest.gridy = row;
        rest.weighty = 1;
        add(new JLabel(), rest);

        units.addActionListener(e -> edit("Change Units", v -> units.getSelectedItem() == v.units() ? v
                : usual((Units) units.getSelectedItem(), v.kind())));
        units.setToolTipText("Changing the units starts again from the usual numbers for them");
        commit(mass, () -> {
            double value = Scale.parse(mass.getText());
            edit("Change Mass", v -> new Potential(v.units(), value, v.kind(), v.values()));
        });
        kind.addActionListener(e -> edit("Change Potential", v -> kind.getSelectedItem() == v.kind() ? v
                : new Potential(v.units(), v.mass(), (Kind) kind.getSelectedItem(),
                        ((Kind) kind.getSelectedItem()).usual(v.units()))));
        spin.addActionListener(e -> {
            if (!loading && spin.getSelectedIndex() >= 0) {
                bench.turnSpin(bench.ways().get(spin.getSelectedIndex()));
            }
        });
        repels.setToolTipText("Turns the potential upside down, which makes its first number less than zero");
        repels.addActionListener(e -> edit("Change Potential", Potential::flipped));
        turn.addActionListener(e -> {
            if (!loading) {
                bench.turn(turn.getSelectedIndex());
            }
        });
        commit(energy, () -> bench.tryEnergy(Scale.parse(energy.getText())));
        lower.addActionListener(e -> bench.select(bench.next(-1)));
        higher.addActionListener(e -> bench.select(bench.next(1)));
        nearest.addActionListener(e -> bench.nearestLevel());
        below.addActionListener(e -> {
            if (!loading) {
                bench.showChance(below.getSelectedIndex() == 1);
            }
        });
        undo.addActionListener(e -> bench.undo());
        redo.addActionListener(e -> bench.redo());
        update();
    }

    /** The usual potential of a kind, or of the first one that makes sense in these units. */
    private static Potential usual(Units units, Kind kind) {
        Potential v = Potential.usual(units, kind.fits(units) ? kind : Kind.in(units).get(0));
        // Two charmed quarks, with half the mass of one.
        return units == Units.HADRON ? new Potential(units, 0.75, v.kind(), v.values()) : v;
    }

    private void slide(int which) {
        if (loading) {
            return;
        }
        boolean moving = sliders[which].getValueIsAdjusting();
        if (moving && !bench.dragging()) {
            bench.beginDrag();
        }
        double share = 2.0 * sliders[which].getValue() / TICKS - 1;
        double sign = bench.potential().values().get(which) < 0 ? -1 : 1;
        // Turning the spin-orbit force off has to be easy.
        boolean off = bench.potential().kind().needs().get(which) == Kind.Value.SPIN_ORBIT
                && sliders[which].getValue() == 0;
        double value = off ? 0 : sign * usual(which) * Math.pow(SLIDE, share);
        double round = new java.math.BigDecimal(value).round(new java.math.MathContext(3)).doubleValue();
        edit("Change Potential", v -> v.with(which, round));
        if (!moving) {
            bench.endDrag("Change Potential");
        }
    }

    private double usual(int which) {
        Potential v = bench.potential();
        return v.kind().usual(v.units()).get(which);
    }

    private void put(JComponent component) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row++;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(2, 0, 2, 0);
        add(component, c);
    }

    private static JPanel pair(Component left, Component right) {
        JPanel panel = new JPanel(new GridLayout(1, 2, 6, 0));
        panel.add(left);
        panel.add(right);
        return panel;
    }

    private static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
        label.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        return label;
    }

    /** Runs an action when a field is finished with, but only if its text was changed. */
    private void commit(JTextField field, Runnable action) {
        Runnable finish = () -> {
            if (!loading && !field.getText().equals(field.getClientProperty("shown"))) {
                try {
                    action.run();
                } catch (NumberFormatException e) {
                    refuse("\u201c" + field.getText() + "\u201d is not a number.");
                }
            }
        };
        field.addActionListener(e -> finish.run());
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                finish.run();
            }
        });
    }

    private static void show(JTextField field, String text) {
        field.setText(text);
        field.putClientProperty("shown", text);
    }

    private void edit(String name, UnaryOperator<Potential> change) {
        if (loading) {
            return;
        }
        try {
            bench.edit(name, change);
        } catch (IllegalArgumentException e) {
            refuse(e.getMessage());
        }
    }

    private void refuse(String reason) {
        update();
        problem.setText(wrapped(reason));
    }

    private static String wrapped(String text) {
        return "<html><body style='width:170px'>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>";
    }

    void update() {
        Potential v = bench.potential();
        loading = true;
        try {
            units.setSelectedItem(v.units());
            show(mass, Scale.plain(v.mass()));
            mass.setToolTipText(v.units().mass().isEmpty() ? "In units of m" : "In " + v.units().mass());
            if (kind.getItemCount() == 0 || !((Kind) kind.getItemAt(0)).fits(v.units())
                    || kind.getItemCount() != Kind.in(v.units()).size()) {
                kind.removeAllItems();
                Kind.in(v.units()).forEach(kind::addItem);
            }
            kind.setSelectedItem(v.kind());
            formula.setText(formula(v.kind()));
            repels.setVisible(v.canFlip());
            repels.setSelected(v.repels());
            for (int i = 0; i < MOST_NUMBERS; i++) {
                boolean used = i < v.values().size();
                rows[i].setVisible(used);
                if (used) {
                    Kind.Value value = v.kind().needs().get(i);
                    String unit = value.unit(v.units());
                    names[i].setText(value.title() + (unit.isEmpty() ? "" : " (" + unit + ")"));
                    show(numbers[i], Scale.plain(v.values().get(i)));
                    if (!sliders[i].getValueIsAdjusting()) {
                        double share = Math.log(Math.abs(v.values().get(i)) / usual(i)) / Math.log(SLIDE);
                        sliders[i].setValue((int) Math.round(TICKS * (share + 1) / 2));
                    }
                }
            }
            turn.setSelectedIndex(bench.l());
            spinRow.setVisible(bench.twoJ() != 0);
            spin.removeAllItems();
            bench.ways().forEach(j -> spin.addItem(j + "/2"));
            spin.setSelectedIndex(bench.ways().indexOf(bench.twoJ()));
            // Levels are good to about eight figures.
            show(energy, Scale.plain(new java.math.BigDecimal(bench.energy()).round(new java.math.MathContext(8))
                    .doubleValue()));
            energyUnits.setText(v.units().energy());
            lower.setEnabled(bench.next(-1) != null);
            higher.setEnabled(bench.next(1) != null);
            int mine = bench.mine().size();
            Level level = bench.level();
            nearest.setEnabled(level == null && mine > 0);
            state.setText(bench.scattering() != null
                    ? "Scattering, \u03b4 = " + Scale.number(bench.scattering().shift(bench.l())) + " rad"
                    : level == null ? "Not a level" : level.name(v.units()) + ": " + (level.nodes() == 0 ? "no nodes"
                    : level.nodes() == 1 ? "1 node" : level.nodes() + " nodes"));
            String letter = "\u2113 = " + bench.l() + (bench.twoJ() == 0 ? "" : ", j = " + bench.twoJ() + "/2");
            count.setText(v.repels() ? "Nothing can be bound."
                    : v.confines() || v.kind() == Kind.COULOMB ? "Levels go on without end."
                    : mine == 0 ? "Nothing is bound at " + letter + "."
                    : mine == 1 ? "1 level at " + letter + "." : mine + " levels at " + letter + ".");
            below.setSelectedIndex(bench.chance() ? 1 : 0);
            undo.setEnabled(bench.canUndo());
            redo.setEnabled(bench.canRedo());
            problem.setText(" ");
        } finally {
            loading = false;
        }
    }

    private static String formula(Kind kind) {
        return switch (kind) {
            case COULOMB -> "V = \u2212Ze\u00b2/r";
            case SCREENED -> "V = \u2212Ze\u00b2exp(\u2212r/\u03bb)/r";
            case WELL -> "V = \u2212V\u2080 inside R";
            case BOX -> "V = 0 inside R, with a wall";
            case OSCILLATOR -> "V = m\u03c9\u00b2r\u00b2/2";
            case NUCLEUS -> "Woods\u2013Saxon and spin\u2013orbit";
            case QUARKS -> "V = M\u2080 \u2212 \u03ba\u0127c/r + \u03c3r";
            case WOODS_SAXON -> "V = \u2212V\u2080/(1 + exp((r \u2212 R)/a))";
        };
    }

    @Override
    public Dimension getPreferredSize() {
        // The width must not depend on what is written in the labels.
        return new Dimension(260, super.getPreferredSize().height);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return visible.height;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
