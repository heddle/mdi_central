package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Scatter;
import edu.cnu.mdi.central.model.Scattering;
import edu.cnu.mdi.central.model.Sweep;
import edu.cnu.mdi.central.model.Units;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/** Cross sections: against energy, and against angle at the energy shown. */
public final class CrossView extends BaseView {

    private static final long serialVersionUID = 1L;
    private static final Color FAINT = new Color(0xcbd5e0);

    private record Wish(Potential potential, double top) {
    }

    private final transient Workbench bench;
    final WavePlot energies = new WavePlot("E", "\u03c3");
    final WavePlot angles = new WavePlot("Angle (degrees)", "d\u03c3/d\u03a9");
    final JComboBox<Scatter.Curve> curve = new JComboBox<>(Scatter.Curve.values());
    final JTextField top = new JTextField(5);
    private final JLabel topUnits = new JLabel();
    final JCheckBox born = new JCheckBox("Born");
    final JLabel numbers = new JLabel(" ");
    final JLabel length = new JLabel(" ");
    private final JPanel plots = new JPanel(new GridBagLayout());
    final transient Latest<Wish, Sweep> worker;
    private transient Sweep sweep;
    private transient Potential measured;
    private boolean holding;
    private boolean loading;

    CrossView(Workbench bench) {
        super(PropertyUtils.TITLE, "Cross Sections",
                PropertyUtils.WIDTH, 480,
                PropertyUtils.HEIGHT, 400,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, true);
        this.bench = bench;
        worker = new Latest<>("Cross sections", wish -> Sweep.of(wish.potential(), wish.top()), this::arrived,
                () -> Sight.of(this));
        JPanel choice = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        choice.add(curve);
        choice.add(new JLabel("up to"));
        choice.add(top);
        choice.add(topUnits);
        choice.add(born);
        born.setToolTipText("Shows the Born approximation too, which takes the potential to be weak");
        JPanel north = new JPanel(new BorderLayout());
        north.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        north.add(choice, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weightx = 1;
        c.weighty = 1;
        c.gridx = 0;
        for (WavePlot plot : List.of(energies, angles)) {
            plots.add(plot.panel(), c);
            addViewPopupTrigger(plot);
        }
        for (Component child : plots.getComponents()) {
            child.setPreferredSize(new Dimension(300, 100));
        }
        JPanel south = new JPanel(new GridLayout(0, 1));
        south.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
        south.add(numbers);
        south.add(length);
        add(north, BorderLayout.NORTH);
        add(plots, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        energies.setDecorations(this::behind, this::front);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Rectangle frame = energies.getActiveBounds();
                if (SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger() && frame != null
                        && frame.contains(e.getPoint()) && bench.potential().scatters()) {
                    holding = true;
                    bench.beginDrag();
                    move(e);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                move(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (holding) {
                    holding = false;
                    bench.endDrag("Change Energy");
                }
            }

            private void move(MouseEvent e) {
                if (holding) {
                    // Zero and below would be a trial.
                    bench.tryEnergy(Math.max(1e-6 * bench.topEnergy(), energies.dataX(e.getX())));
                }
            }
        };
        energies.addMouseListener(mouse);
        energies.addMouseMotionListener(mouse);
        energies.setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));

        curve.addActionListener(e -> change(s -> s.withCurve((Scatter.Curve) curve.getSelectedItem())));
        born.addActionListener(e -> change(s -> s.withBorn(born.isSelected())));
        top.addActionListener(e -> setTop());
        top.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                setTop();
            }
        });
        bench.addListener(this::update);
        update();
    }

    private void change(UnaryOperator<Scatter> how) {
        if (!loading) {
            bench.show(how.apply(bench.scatter()));
        }
    }

    private void setTop() {
        if (loading || top.getText().equals(top.getClientProperty("shown"))) {
            return;
        }
        try {
            double wanted = Scale.parse(top.getText());
            if (wanted > 0 && bench.potential().scatters()) {
                change(s -> s.withTop(Math.min(wanted, Scattering.mostEnergy(bench.potential()))));
            }
        } catch (NumberFormatException e) {
            // The old number comes back.
        }
        update();
    }

    private void arrived(Sweep made) {
        sweep = made;
        drawEnergies();
    }

    private void update() {
        Potential v = bench.potential();
        Scatter s = bench.scatter();
        Units units = v.units();
        loading = true;
        try {
            curve.setSelectedItem(s.curve());
            born.setSelected(s.born());
            String text = !v.scatters() ? "" : Scale.plain(bench.topEnergy());
            top.setText(text);
            top.putClientProperty("shown", text);
            top.setEnabled(v.scatters());
            topUnits.setText(units.energy());
        } finally {
            loading = false;
        }
        if (!v.scatters()) {
            sweep = null;
            worker.want(null);
        } else {
            worker.want(new Wish(v, bench.topEnergy()));
        }
        drawEnergies();
        drawAngles();
        write();
    }

    private static String area(Units units) {
        return units.length().isEmpty() ? "" : " " + units.length() + "\u00b2";
    }

    private void write() {
        Scattering s = bench.scattering();
        Potential v = bench.potential();
        if (s == null) {
            numbers.setText(v.confines() ? "Nothing gets out of this potential, so nothing scatters."
                    : !v.scatters() ? "Scattering is not worked out for particles with spin. Use Woods\u2013Saxon."
                    : "Click in the upper plot to send in a beam.");
        } else if (!s.hasTotal()) {
            numbers.setText("The force reaches so far that the total is infinite.");
        } else {
            double total = s.total();
            String extra = v.units() == Units.NUCLEAR ? " = " + Scale.number(total / 100) + " b" : "";
            String ball = v.kind() == Kind.WELL || v.kind() == Kind.WOODS_SAXON
                    ? " = " + Scale.number(total / (Math.PI * v.size() * v.size())) + " \u03c0R\u00b2" : "";
            numbers.setText("\u03c3 = " + Scale.number(total) + area(v.units()) + extra + ball + ", with "
                    + String.format(java.util.Locale.US, "%.1f", 100 * s.part(bench.l()) / total) + "% from \u2113 = " + bench.l());
        }
        if (!v.scatters() || v.kind() == Kind.COULOMB) {
            length.setText(" ");
        } else if (!v.equals(measured)) {
            length.setText("Scattering length " + Scale.number(Scattering.length(v))
                    + (v.units().length().isEmpty() ? "" : " " + v.units().length()));
        }
        measured = v;
    }

    private void drawEnergies() {
        Units units = bench.potential().units();
        Scatter.Curve kind = bench.scatter().curve();
        energies.getParameters().setXLabel(units.energy().isEmpty() ? "E" : "E (" + units.energy() + ")");
        energies.getParameters().setYLabel(kind == Scatter.Curve.SHIFTS ? "\u03b4 / \u03c0"
                : units.length().isEmpty() ? "\u03c3" : "\u03c3 (" + units.length() + "\u00b2)");
        if (sweep == null || !bench.potential().scatters()) {
            energies.setTraces(List.of());
            energies.setNames();
            return;
        }
        List<Sweep.Point> points = sweep.points();
        int l = bench.l();
        // The axis follows the curve, which may be a little behind.
        Scale x = Scale.around(0, points.get(points.size() - 1).energy(), 6);
        String mine = "\u2113 = " + l;
        if (kind == Scatter.Curve.SHIFTS) {
            List<WavePlot.Trace> traces = new ArrayList<>();
            traces.add(trace(points, p -> p.shifts()[l] / Math.PI, WavePlot.BLUE, 2));
            for (int other = 0; other < points.get(0).shifts().length; other++) {
                int which = other;
                if (other != l) {
                    traces.add(trace(points, p -> p.shifts()[which] / Math.PI, new Color(0xa0aec0), 1));
                }
            }
            double low = 0;
            double high = 0;
            // Those of a Coulomb potential go off to infinity at zero energy.
            double from = 0.02 * points.get(points.size() - 1).energy();
            for (Sweep.Point p : points) {
                for (double shift : p.shifts()) {
                    if (sweep.potential().kind() != Kind.COULOMB || p.energy() > from) {
                        low = Math.min(low, shift / Math.PI);
                        high = Math.max(high, shift / Math.PI);
                    }
                }
            }
            double room = 0.05 * Math.max(high - low, 0.01);
            energies.setScales(x, Scale.around(low < 0 ? low - room : 0, high > 0 ? high + room : 0, 4));
            energies.setTraces(traces);
            energies.setNames(mine, "other \u2113 to 6");
            return;
        }
        if (sweep.potential().kind() == Kind.COULOMB) {
            energies.setScales(x, Scale.around(0, 1, 4));
            energies.setTraces(List.of());
            energies.setNames();
            return;
        }
        WavePlot.Trace total = trace(points, Sweep.Point::total, WavePlot.DARK, 2);
        WavePlot.Trace part = trace(points, p -> p.parts()[l], WavePlot.BLUE, 2);
        double most = java.util.Arrays.stream(total.y()).max().orElse(1);
        double least = java.util.Arrays.stream(total.y()).min().orElse(1);
        List<WavePlot.Trace> traces = new ArrayList<>(List.of(total, part));
        double disk = sweep.potential().classicalCrossSection();
        if (!Double.isNaN(disk)) {
            traces.add(trace(points, p -> disk, WavePlot.GRAY, 1.5f, true));
            most = Math.max(most, disk);
            least = Math.min(least, disk);
        }
        if (kind == Scatter.Curve.LOG) {
            energies.setLogScales(x, Math.max(least / 10, most * 1e-9), most);
        } else {
            energies.setScales(x, Scale.around(0, 1.05 * most, 4));
        }
        energies.setTraces(traces);
        energies.setNames("All \u2113", mine, "Classical, \u03c0R\u00b2");
    }

    private static WavePlot.Trace trace(List<Sweep.Point> points, ToDoubleFunction<Sweep.Point> what, Color color,
            float width) {
        return trace(points, what, color, width, false);
    }

    private static WavePlot.Trace trace(List<Sweep.Point> points, ToDoubleFunction<Sweep.Point> what, Color color,
            float width, boolean dashed) {
        return new WavePlot.Trace(points.stream().mapToDouble(Sweep.Point::energy).toArray(),
                points.stream().mapToDouble(what).toArray(), color, width, dashed);
    }

    private void behind(Graphics2D g) {
        if (bench.scatter().curve() == Scatter.Curve.SHIFTS && sweep != null
                && energies.getParameters().getManualYMax() - energies.getParameters().getManualYMin() < 10) {
            // A shift of a whole pi is as good as none.
            for (int i = -20; i <= 20; i++) {
                energies.horizontal(g, i, FAINT, 1, i != 0);
            }
        }
    }

    private void front(Graphics2D g) {
        if (bench.scattering() != null) {
            energies.vertical(g, bench.energy(), WavePlot.GREEN, 2, false);
        }
        if (energies.traces().isEmpty() && bench.potential().kind() == Kind.COULOMB) {
            Rectangle frame = energies.getActiveBounds();
            g.setColor(WavePlot.GRAY);
            g.drawString("The total is infinite. Phase shift can be shown.", frame.x + 12,
                    frame.y + 8 + g.getFontMetrics().getAscent());
        }
    }

    private void drawAngles() {
        Scattering s = bench.scattering();
        Units units = bench.potential().units();
        angles.getParameters().setYLabel("d\u03c3/d\u03a9" + (units.length().isEmpty() ? "" : " (" + units.length()
                + "\u00b2/sr)"));
        if (s == null) {
            angles.setTraces(List.of());
            angles.setNames();
            return;
        }
        // Rutherford's goes to infinity straight ahead.
        double from = s.hasTotal() ? 0 : 3;
        int n = 720;
        double[] x = new double[n + 1];
        double[] y = new double[n + 1];
        double[] weak = new double[n + 1];
        boolean both = bench.scatter().born();
        double low = Double.POSITIVE_INFINITY;
        double high = 0;
        for (int i = 0; i <= n; i++) {
            x[i] = from + (180 - from) * i / n;
            double angle = Math.toRadians(x[i]);
            y[i] = s.differential(angle);
            weak[i] = both ? s.born(angle) : y[i];
            low = Math.min(low, y[i]);
            high = Math.max(high, Math.max(y[i], weak[i]));
        }
        Scale across = new Scale(0, 180, 30, 0);
        // At least two powers of ten, and not so many that a zero takes all the room.
        angles.setLogScales(across, Math.max(high * 1e-7, Math.min(low, high / 10)), high);
        List<WavePlot.Trace> traces = new ArrayList<>();
        traces.add(new WavePlot.Trace(x, y, WavePlot.DARK, 2, false));
        if (both) {
            traces.add(new WavePlot.Trace(x, weak, WavePlot.PURPLE, 2, true));
        }
        angles.setTraces(traces);
        if (both) {
            angles.setNames(s.hasTotal() ? "Exact" : "Rutherford, exact", "Born");
        } else {
            angles.setNames();
        }
    }

    void placeBoxesAfresh() {
        energies.placeBoxesAfresh();
        angles.placeBoxesAfresh();
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new CrossViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return plots;
    }

    @Override
    public void prepareForExit() {
        worker.shutDown();
        energies.shutDown();
        angles.shutDown();
        super.prepareForExit();
    }
}
