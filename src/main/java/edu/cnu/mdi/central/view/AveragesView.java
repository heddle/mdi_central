package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import edu.cnu.mdi.central.model.Level;
import edu.cnu.mdi.central.model.RadialWave;
import edu.cnu.mdi.central.model.Units;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/** What measurements on the state shown would give on average. */
public final class AveragesView extends BaseView {

    private static final long serialVersionUID = 1L;

    private final transient Workbench bench;
    private final JLabel heading = new JLabel(" ");
    final DefaultTableModel rows = new DefaultTableModel(new String[] { "Quantity", "Value" }, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JScrollPane pane;

    AveragesView(Workbench bench) {
        super(PropertyUtils.TITLE, "Averages",
                PropertyUtils.WIDTH, 480,
                PropertyUtils.HEIGHT, 340,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, true);
        this.bench = bench;
        JPanel north = new JPanel(new BorderLayout());
        heading.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        north.add(heading, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        JTable table = new JTable(rows);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(260);
        table.getColumnModel().getColumn(1).setPreferredWidth(160);
        pane = new JScrollPane(table);
        add(north, BorderLayout.NORTH);
        add(pane, BorderLayout.CENTER);
        addViewPopupTrigger(table);
        bench.addListener(this::update);
        update();
    }

    private void update() {
        Level level = bench.level();
        List<String[]> lines = level == null ? List.of() : lines(bench.state());
        heading.setText(level == null ? bench.scattering() != null ? "A beam goes on forever, so there is no state to average over."
                : "Not a level, so there is no state to average over."
                : "In " + level.name(bench.potential().units()));
        // Row by row, so that the table stays scrolled where it was.
        for (int i = 0; i < lines.size(); i++) {
            if (i < rows.getRowCount()) {
                rows.setValueAt(lines.get(i)[0], i, 0);
                rows.setValueAt(lines.get(i)[1], i, 1);
            } else {
                rows.addRow(lines.get(i));
            }
        }
        rows.setRowCount(lines.size());
    }

    private static List<String[]> lines(RadialWave w) {
        RadialWave.Averages a = w.averages();
        Units units = w.potential().units();
        String energy = units.energy().isEmpty() ? "" : " " + units.energy();
        String length = units.length().isEmpty() ? "" : " " + units.length();
        String per = units.length().isEmpty() ? "" : " /" + units.length();
        List<String[]> lines = new ArrayList<>();
        // The size of the energies involved tells a true zero from rounding.
        double size = 1e-9 * (Math.abs(a.potential()) + a.radial() + a.around());
        lines.add(row("Energy E", clean(w.energy(), size) + energy));
        lines.add(row("Potential energy \u27e8V\u27e9", clean(a.potential(), size) + energy));
        lines.add(row("Kinetic energy, in and out", clean(a.radial(), size) + energy));
        lines.add(row("Kinetic energy, going around", clean(a.around(), size) + energy));
        lines.add(row("Most probable distance", Scale.number(w.mostLikely()) + length));
        lines.add(row("Average distance \u27e8r\u27e9", Scale.number(a.r()) + length));
        lines.add(row("Root mean square \u221a\u27e8r\u00b2\u27e9", Scale.number(a.rms()) + length));
        lines.add(row("Uncertainty \u03c3r", Scale.number(a.spread()) + length));
        lines.add(row("\u27e81/r\u27e9", Scale.number(a.inverse()) + per));
        lines.add(row("Where E < effective V", percent(a.forbidden())));
        lines.add(row("Chance per volume at the center", Scale.number(a.center()) + (length.isEmpty() ? "" : per + "\u00b3")));
        return lines;
    }

    private static String clean(double value, double size) {
        return Scale.number(Math.abs(value) < size ? 0 : value);
    }

    private static String[] row(String name, String value) {
        return new String[] { name, value };
    }

    private static String percent(double share) {
        double hundred = 100 * share;
        return share < 1e-12 ? "0%" : hundred < 0.01 ? "less than 0.01%" : String.format(Locale.US, "%.2f%%", hundred);
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new AveragesViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return pane;
    }
}
