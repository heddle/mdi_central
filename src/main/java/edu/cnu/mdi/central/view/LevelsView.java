package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.Radial;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/** All the levels, with a column for each angular momentum. */
public final class LevelsView extends BaseView {

    private static final long serialVersionUID = 1L;

    private final transient Workbench bench;
    final LevelsPanel levels;
    final JCheckBox even = new JCheckBox("Even spacing");
    final JCheckBox shells = new JCheckBox("Shells");
    final JLabel shared = new JLabel(" ");
    final JLabel compared = new JLabel(" ");
    private edu.cnu.mdi.central.model.Kind last;

    LevelsView(Workbench bench) {
        super(PropertyUtils.TITLE, "Levels",
                PropertyUtils.WIDTH, 480,
                PropertyUtils.HEIGHT, 400,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, true);
        this.bench = bench;
        levels = new LevelsPanel(bench);
        even.setToolTipText("Shows only the order of the levels, which helps when they are crowded");
        even.addActionListener(e -> levels.setEven(even.isSelected()));
        JPanel north = new JPanel(new BorderLayout());
        north.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
        shells.setToolTipText("Marks the wide gaps with the number of particles of spin one half that fit in below");
        shells.addActionListener(e -> levels.setShells(shells.isSelected()));
        JPanel choice = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        choice.add(even);
        choice.add(shells);
        north.add(choice, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        JPanel south = new JPanel(new java.awt.GridLayout(0, 1));
        south.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
        south.add(shared);
        south.add(compared);
        add(north, BorderLayout.NORTH);
        add(levels, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        addViewPopupTrigger(levels);
        bench.addListener(this::update);
        update();
    }

    private void update() {
        Level level = bench.level();
        if (bench.potential().kind() != last) {
            last = bench.potential().kind();
            // Shells are what this kind is for.
            shells.setVisible(last != edu.cnu.mdi.central.model.Kind.QUARKS);
            shells.setSelected(last.spins());
            levels.setShells(last.spins());
        }
        compare();
        if (level == null) {
            shared.setText(bench.levels().isEmpty() ? "Nothing is bound." : "Click a level to see its wave.");
        } else {
            List<Level> same = bench.levels().stream().filter(v -> Radial.same(v, level)).toList();
            int states = same.stream().mapToInt(Level::states).sum();
            String names = String.join(", ", same.stream().map(v -> v.name(bench.potential().units())).toList());
            shared.setText(names + ": " + (states == 1 ? "1 state has" : states + " states share") + " this energy"
                    + (level.twoJ() == 0 && last != edu.cnu.mdi.central.model.Kind.QUARKS ? ", " + 2 * states + " with spin." : "."));
        }
        levels.repaint();
    }

    private void compare() {
        compared.setVisible(!bench.measured().isEmpty());
        if (!bench.measured().isEmpty()) {
            double miss = bench.miss();
            String unit = bench.potential().units().energy();
            compared.setText("Circles are measured. " + (Double.isNaN(miss) ? "Not all of them have a level here."
                    : "The levels miss them by " + Scale.number(miss) + (unit.isEmpty() ? "" : " " + unit)
                            + (bench.measured().size() > 1 ? " (rms)." : ".")));
        }
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new LevelsViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return levels;
    }
}
