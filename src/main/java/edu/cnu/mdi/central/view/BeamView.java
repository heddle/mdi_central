package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

import edu.cnu.mdi.central.model.Beam;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Scatter;
import edu.cnu.mdi.central.model.Scattering;
import edu.cnu.mdi.splot.plot.PlotPanel;
import edu.cnu.mdi.ui.colors.ColorScaleBar;
import edu.cnu.mdi.ui.colors.ScientificColorMap;
import edu.cnu.mdi.ui.fonts.Fonts;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/** The wave of a beam as it goes past the potential. */
public final class BeamView extends BaseView {

    private static final long serialVersionUID = 1L;
    private static final int POINTS = 320;
    /** How many seconds the waves take to move on by one. */
    private static final double PERIOD = 1.5;

    /** A picture, with the potential it belongs to. */
    private record Result(Beam beam, Potential potential) {
    }

    private final transient Workbench bench;
    final JComboBox<Scatter.Show> show = new JComboBox<>(Scatter.Show.values());
    final JButton play = new JButton("Play");
    final BeamPlot plot = new BeamPlot();
    private final PlotPanel panel = WavePlot.panel(plot);
    private final Host host = new Host();
    private final ColorScaleBar key = new ColorScaleBar(ScientificColorMap.ORANGE_BLUE);
    final JLabel reading = new JLabel(" ");
    private transient Point mouse;
    final transient Latest<Scattering, Result> worker;
    private transient Result result;
    private final transient Timer clock = new Timer(33, e -> tick());
    private long last;
    private double phase;
    private boolean loading;

    BeamView(Workbench bench) {
        super(PropertyUtils.TITLE, "Scattered Wave",
                PropertyUtils.WIDTH, 480,
                PropertyUtils.HEIGHT, 400,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, true);
        this.bench = bench;
        worker = new Latest<>("Scattered wave", s -> new Result(Beam.of(s, POINTS), s.potential()), made -> {
            result = made;
            showResult();
        }, () -> Sight.of(this));
        JPanel choice = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        choice.add(show);
        choice.add(play);
        key.setFont(Fonts.tinyFont);
        key.setBarHeight(8);
        key.setPreferredSize(new Dimension(150, key.getPreferredSize().height));
        choice.add(key);
        reading.setFont(Fonts.mediumFont);
        choice.add(reading);
        JPanel north = new JPanel(new BorderLayout());
        north.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        north.add(choice, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        add(north, BorderLayout.NORTH);
        panel.setColor(Color.WHITE);
        host.add(panel);
        add(host, BorderLayout.CENTER);
        addViewPopupTrigger(host);
        addViewPopupTrigger(panel);
        addViewPopupTrigger(plot);
        MouseAdapter reader = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                mouse = e.getPoint();
                read();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                mouse = null;
                read();
            }
        };
        plot.addMouseListener(reader);
        plot.addMouseMotionListener(reader);
        show.addActionListener(e -> {
            if (!loading) {
                bench.show(bench.scatter().withShow((Scatter.Show) show.getSelectedItem()));
            }
        });
        play.addActionListener(e -> {
            if (clock.isRunning()) {
                clock.stop();
            } else {
                last = System.nanoTime();
                clock.start();
            }
            update();
        });
        bench.addListener(this::update);
        update();
    }

    private void tick() {
        long now = System.nanoTime();
        // A long wait, as when the computer sleeps, should not be a jump.
        phase += 2 * Math.PI * Math.min(0.2, (now - last) / 1e9) / PERIOD;
        last = now;
        if (result != null && Sight.of(this)) {
            plot.setPhase(phase);
            read();
        }
    }

    private void update() {
        Scattering s = bench.scattering();
        boolean moves = s != null && bench.scatter().show() != Scatter.Show.CHANCE;
        if (!moves) {
            clock.stop();
        }
        loading = true;
        show.setSelectedItem(bench.scatter().show());
        loading = false;
        play.setEnabled(moves);
        play.setText(clock.isRunning() ? "Stop" : "Play");
        if (s == null) {
            result = null;
        }
        worker.want(s);
        showResult();
    }

    /** How far the waves have moved on, as an angle. */
    double phase() {
        return phase;
    }

    /** Says where the mouse is and what the wave is there. */
    private void read() {
        String text = " ";
        if (result != null && mouse != null && plot.getActiveBounds() != null
                && plot.getActiveBounds().contains(mouse)) {
            Point2D.Double at = new Point2D.Double();
            plot.screenToData(mouse, at);
            double value = plot.getPlotData().getFieldData().valueAt(at.x, at.y);
            if (!Double.isNaN(value)) {
                int places = 2 + Scale.around(0, plot.getWorld().width / 2, 2).decimals();
                int digits = 1 + Scale.around(0, plot.most(), 2).decimals();
                text = String.format(Locale.US, "z %." + places + "f  x %." + places + "f  %s %." + digits + "f", at.x, at.y,
                        bench.scatter().show() == Scatter.Show.CHANCE ? "|\u03c8|\u00b2" : "\u03c8", value)
                        .replace('-', '\u2212');
            }
        }
        reading.setText(text);
    }

    /** Shows the newest result, if there is one. */
    private void showResult() {
        if (result != null) {
            Scatter.Show what = bench.scatter().show();
            plot.setBeam(result.beam(), result.potential(), what, phase);
            String most = String.format(Locale.US, "%.2g", plot.most());
            // The chance is never below zero, so it uses only half of the colors.
            Color[] colors = ScientificColorMap.ORANGE_BLUE.scale();
            if (what == Scatter.Show.CHANCE) {
                key.setScale(new Color[] { colors[1], colors[2] });
                key.setTickLabels("0", most);
            } else {
                key.setScale(colors);
                key.setTickLabels("\u2212" + most, "0", most);
            }
        }
        key.setVisible(result != null);
        panel.setVisible(result != null);
        host.repaint();
        read();
    }

    /** Keeps the plot about square and in the middle, so that the label of its x axis stays close to it. */
    private final class Host extends JPanel {

        private static final long serialVersionUID = 1L;

        Host() {
            super(null);
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(300, 200));
        }

        @Override
        public void doLayout() {
            int side = Math.min(getWidth(), getHeight());
            panel.setBounds((getWidth() - side) / 2, 0, side, getHeight());
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (result == null && bench.scattering() == null) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(Fonts.mediumFont);
                g2.setColor(WavePlot.GRAY);
                g2.drawString(bench.potential().scatters() ? "Choose an energy above zero to send in a beam."
                        : "There is no scattering in this potential.", 12, 24);
                g2.dispose();
            }
        }
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new BeamViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return host;
    }

    @Override
    public void prepareForExit() {
        clock.stop();
        worker.shutDown();
        super.prepareForExit();
    }
}
