package edu.cnu.mdi.central.view;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

import javax.swing.JPanel;

import edu.cnu.mdi.central.model.Cloud;
import edu.cnu.mdi.ui.fonts.Fonts;

/** Draws a slice, with color for the phase of the wave and more of it for a larger wave. */
final class SlicePanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final BufferedImage RING = ring();

    private final transient Workbench bench;
    private final transient OrbitalScene scene;
    private transient OrbitalScene.Picture drawn;
    private transient BufferedImage image;

    SlicePanel(Workbench bench, OrbitalScene scene) {
        this.bench = bench;
        this.scene = scene;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(300, 200));
    }

    void update() {
        OrbitalScene.Picture picture = scene.picture();
        if (picture != drawn) {
            drawn = picture;
            image = picture == null ? null : paint(picture);
            repaint();
        }
    }

    /** Colors in the wave, and a line where the surface in the other view goes through. */
    static BufferedImage paint(OrbitalScene.Picture picture) {
        Cloud.Moment slice = picture.slice();
        int n = slice.nx();
        int[] pixels = new int[n * n];
        float[] rgb = new float[3];
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int at = i + n * j;
                PhaseColor.of(slice.re()[at], slice.im()[at], rgb);
                // The slice can go closer to the center than the cube did.
                // The root brings out the faint parts far from it.
                float much = (float) Math.sqrt(Math.min(1, slice.size()[at] / picture.most()));
                boolean in = slice.size()[at] > picture.edge();
                if (i > 0 && j > 0 && (in != slice.size()[at - 1] > picture.edge()
                        || in != slice.size()[at - n] > picture.edge())) {
                    pixels[i + n * (n - 1 - j)] = 0x4a5568;
                    continue;
                }
                int color = 0;
                for (float part : rgb) {
                    color = color << 8 | Math.round(255 * (1 - much * (1 - part)));
                }
                pixels[i + n * (n - 1 - j)] = color;
            }
        }
        BufferedImage image = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, n, n, pixels, 0, n);
        return image;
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
            if (image == null) {
                g2.setColor(WavePlot.GRAY);
                g2.drawString(bench.level() == null ? "Not a level, so there is no orbital." : " ", 12, 24);
            } else {
                draw(g2);
            }
        } finally {
            g2.dispose();
        }
    }

    private void draw(Graphics2D g2) {
        FontMetrics fm = g2.getFontMetrics();
        int left = 58;
        int below = 2 * fm.getHeight() + 8;
        int key = 110;
        int side = Math.max(20, Math.min(getWidth() - left - key, getHeight() - below - 8));
        Rectangle frame = new Rectangle(left + Math.max(0, (getWidth() - left - key - side) / 2), 8, side, side);
        g2.drawImage(image, frame.x, frame.y, frame.width, frame.height, null);
        g2.setColor(new Color(0xa0aec0));
        g2.draw(frame);

        double size = drawn.size();
        // Ticks at the round numbers that fit inside.
        double step = Scale.around(0, size, 2).step();
        int places = Scale.around(0, size, 2).decimals();
        int count = (int) Math.floor(size / step + 1e-9);
        g2.setColor(WavePlot.DARK);
        for (int i = -count; i <= count; i++) {
            double share = 0.5 + 0.5 * i * step / size;
            double x = frame.x + share * frame.width;
            double y = frame.y + (1 - share) * frame.height;
            String label = i == 0 ? "0" : String.format(Locale.US, "%." + places + "f", i * step).replace('-', '\u2212');
            g2.draw(new Line2D.Double(x, frame.y + frame.height, x, frame.y + frame.height + 4.0));
            g2.draw(new Line2D.Double(frame.x - 4.0, y, frame.x, y));
            g2.drawString(label, (float) x - fm.stringWidth(label) / 2f, frame.y + frame.height + 4f + fm.getAscent());
            g2.drawString(label, frame.x - 7f - fm.stringWidth(label), (float) y + fm.getAscent() / 2f - 1);
        }
        String unit = bench.potential().units().length();
        String across = drawn.plane().across() + (unit.isEmpty() ? "" : " (" + unit + ")");
        g2.drawString(across, frame.x + (frame.width - fm.stringWidth(across)) / 2f,
                frame.y + frame.height + 4f + fm.getHeight() + fm.getAscent());
        g2.drawString(drawn.plane().up(), frame.x - 52, frame.y + frame.height / 2f);
        key(g2, frame.x + frame.width + 56, frame.y + 56);
    }

    /** The ring of colors, drawn only once and larger than it is shown. */
    private static BufferedImage ring() {
        int n = 240;
        BufferedImage ring = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        float[] rgb = new float[3];
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                double x = (i + 0.5) / n * 2 - 1;
                double y = 1 - (j + 0.5) / n * 2;
                double r = Math.hypot(x, y);
                // How much of the pixel is between the two circles.
                double cover = Math.min(1, Math.max(0, Math.min((0.97 - r) * n / 4, (r - 0.62) * n / 4)));
                PhaseColor.of((float) x, (float) y, rgb);
                ring.setRGB(i, j, (int) (255 * cover) << 24 | new Color(rgb[0], rgb[1], rgb[2]).getRGB() & 0xffffff);
            }
        }
        return ring;
    }

    /** A ring that shows which color stands for which phase. */
    private void key(Graphics2D g2, int x, int y) {
        FontMetrics fm = g2.getFontMetrics();
        int out = 24;
        g2.drawImage(RING, x - 30, y - 30, 60, 60, null);
        g2.setColor(WavePlot.DARK);
        float middle = y + fm.getAscent() / 2f - 1;
        g2.drawString("+", x + out + 8, middle);
        g2.drawString("\u2212", x - out - 8 - fm.stringWidth("\u2212"), middle);
        g2.drawString("i", x - fm.stringWidth("i") / 2f, y - out - 8);
        g2.drawString("\u2212i", x - fm.stringWidth("\u2212i") / 2f, y + out + 6 + fm.getAscent());
    }
}
