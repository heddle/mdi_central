package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

import edu.cnu.mdi.central.model.Beam;
import edu.cnu.mdi.central.model.Kind;
import edu.cnu.mdi.central.model.Potential;
import edu.cnu.mdi.central.model.Scatter;
import edu.cnu.mdi.central.model.Scattering;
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
    private final Canvas canvas = new Canvas();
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
            canvas.paintAgain();
        }, () -> Sight.of(this));
        JPanel choice = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        choice.add(show);
        choice.add(play);
        JPanel north = new JPanel(new BorderLayout());
        north.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        north.add(choice, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        add(north, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        addViewPopupTrigger(canvas);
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
        if (Sight.of(this)) {
            canvas.paintAgain();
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
        canvas.paintAgain();
    }

    /** How far the waves have moved on, as an angle. */
    double phase() {
        return phase;
    }

    private final class Canvas extends JPanel {

        private static final long serialVersionUID = 1L;
        private final transient BufferedImage image = new BufferedImage(POINTS, POINTS, BufferedImage.TYPE_INT_RGB);
        private final int[] pixels = new int[POINTS * POINTS];
        private transient Beam scaled;
        private Scatter.Show scaledFor;
        private double most;

        Canvas() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(300, 200));
        }

        void paintAgain() {
            if (result != null) {
                color(result.beam());
            }
            repaint();
        }

        private void color(Beam beam) {
            Scatter.Show what = bench.scatter().show();
            boolean out = what == Scatter.Show.SCATTERED && beam.reOut() != null;
            float[] re = out ? beam.reOut() : beam.re();
            float[] im = out ? beam.imOut() : beam.im();
            if (beam != scaled || what != scaledFor) {
                scaled = beam;
                scaledFor = what;
                double[] sizes = new double[re.length / 7];
                for (int i = 0; i < sizes.length; i++) {
                    sizes[i] = Math.hypot(re[7 * i], im[7 * i]);
                }
                Arrays.sort(sizes);
                // A few places close to the center may be far larger than all the rest.
                double large = sizes[(int) (0.985 * sizes.length)];
                most = out ? Math.max(1e-9, large) : Math.max(1.2, large);
            }
            double c = Math.cos(phase);
            double s = Math.sin(phase);
            int n = beam.n();
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    int at = i + n * j;
                    double value = what == Scatter.Show.CHANCE
                            ? (re[at] * re[at] + im[at] * im[at]) / (most * most)
                            : (re[at] * c + im[at] * s) / most;
                    pixels[i + n * (n - 1 - j)] = shade(Math.max(-1, Math.min(1, value)));
                }
            }
            image.setRGB(0, 0, n, n, pixels, 0, n);
        }

        /** White for zero, blue above and orange below. */
        private static int shade(double value) {
            int[] full = value >= 0 ? new int[] { 43, 95, 176 } : new int[] { 214, 104, 32 };
            double much = Math.abs(value);
            int color = 0;
            for (int part : full) {
                color = color << 8 | (int) Math.round(255 - much * (255 - part));
            }
            return color;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.setFont(Fonts.mediumFont);
                if (result != null) {
                    draw(g2);
                } else if (bench.scattering() == null) {
                    g2.setColor(WavePlot.GRAY);
                    g2.drawString(bench.potential().scatters() ? "Choose an energy above zero to send in a beam."
                            : "There is no scattering in this potential.", 12, 24);
                }
            } finally {
                g2.dispose();
            }
        }

        private void draw(Graphics2D g2) {
            FontMetrics fm = g2.getFontMetrics();
            int left = 64;
            int below = 2 * fm.getHeight() + 8;
            int side = Math.max(20, Math.min(getWidth() - left - 12, getHeight() - below - 8));
            Rectangle frame = new Rectangle(left + Math.max(0, (getWidth() - left - 12 - side) / 2), 8, side, side);
            g2.drawImage(image, frame.x, frame.y, frame.width, frame.height, null);
            double size = result.beam().size();
            Potential v = result.potential();
            if (v.kind() != Kind.COULOMB) {
                double radius = v.range() / size * side / 2;
                g2.setColor(WavePlot.DARK);
                g2.setStroke(WavePlot.stroke(1.2f, v.kind() != Kind.WELL));
                g2.draw(new Ellipse2D.Double(frame.getCenterX() - radius, frame.getCenterY() - radius, 2 * radius,
                        2 * radius));
                g2.setStroke(WavePlot.stroke(1, false));
            }
            g2.setColor(new Color(0xa0aec0));
            g2.draw(frame);
            double step = Scale.around(0, size, 2).step();
            int places = Scale.around(0, size, 2).decimals();
            int count = (int) Math.floor(size / step + 1e-9);
            g2.setColor(WavePlot.DARK);
            for (int i = -count; i <= count; i++) {
                double share = 0.5 + 0.5 * i * step / size;
                double x = frame.x + share * side;
                double y = frame.y + (1 - share) * side;
                String label = i == 0 ? "0"
                        : String.format(Locale.US, "%." + places + "f", i * step).replace('-', '\u2212');
                g2.draw(new Line2D.Double(x, frame.y + side, x, frame.y + side + 4.0));
                g2.draw(new Line2D.Double(frame.x - 4.0, y, frame.x, y));
                g2.drawString(label, (float) x - fm.stringWidth(label) / 2f, frame.y + side + 4f + fm.getAscent());
                g2.drawString(label, frame.x - 7f - fm.stringWidth(label), (float) y + fm.getAscent() / 2f - 1);
            }
            String unit = v.units().length();
            String across = "z" + (unit.isEmpty() ? "" : " (" + unit + ")") + ", the way the beam goes \u2192";
            g2.drawString(across, frame.x + (side - fm.stringWidth(across)) / 2f,
                    frame.y + side + 4f + fm.getHeight() + fm.getAscent());
            g2.drawString("x", frame.x - 54, frame.y + side / 2f);
            if (v.kind() == Kind.COULOMB && bench.scatter().show() == Scatter.Show.SCATTERED) {
                String note = "There is no telling the parts apart, so this is all of it.";
                g2.setColor(Color.WHITE);
                g2.fillRect(frame.x + 6, frame.y + 6, fm.stringWidth(note) + 8, fm.getHeight() + 4);
                g2.setColor(WavePlot.DARK);
                g2.drawString(note, frame.x + 10, frame.y + 8 + fm.getAscent());
            }
        }
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new BeamViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return canvas;
    }

    @Override
    public void prepareForExit() {
        clock.stop();
        worker.shutDown();
        super.prepareForExit();
    }
}
