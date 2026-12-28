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
    final JLabel shared = new JLabel(" ");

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
        north.add(even, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        shared.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
        add(north, BorderLayout.NORTH);
        add(levels, BorderLayout.CENTER);
        add(shared, BorderLayout.SOUTH);
        addViewPopupTrigger(levels);
        bench.addListener(this::update);
        update();
    }

    private void update() {
        Level level = bench.level();
        if (level == null) {
            shared.setText(bench.levels().isEmpty() ? "Nothing is bound." : "Click a level to see its wave.");
        } else {
            List<Level> same = bench.levels().stream().filter(v -> Radial.same(v, level)).toList();
            int states = same.stream().mapToInt(Level::states).sum();
            String names = String.join(", ", same.stream().map(v -> v.name(bench.potential().units())).toList());
            shared.setText(names + ": " + (states == 1 ? "1 state has" : states + " states share") + " this energy, "
                    + 2 * states + " with spin.");
        }
        levels.repaint();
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
