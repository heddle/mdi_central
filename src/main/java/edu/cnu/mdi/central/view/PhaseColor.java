package edu.cnu.mdi.central.view;

/** Colors for the phase of a wave: blue for positive, orange for negative, and green and purple for \u00b1i. */
final class PhaseColor {

    private static final float[] BLUE = { 0.20f, 0.42f, 0.80f };
    private static final float[] ORANGE = { 0.90f, 0.46f, 0.13f };
    private static final float[] GREEN = { 0.20f, 0.62f, 0.40f };
    private static final float[] PURPLE = { 0.60f, 0.35f, 0.80f };

    private PhaseColor() {
    }

    /** The color of a complex number, whatever its size, as red, green and blue from 0 to 1. */
    static void of(float re, float im, float[] rgb) {
        float a = re * re;
        float b = im * im;
        float share = a + b > 0 ? a / (a + b) : 1;
        float[] real = re >= 0 ? BLUE : ORANGE;
        float[] imaginary = im >= 0 ? GREEN : PURPLE;
        for (int i = 0; i < 3; i++) {
            rgb[i] = share * real[i] + (1 - share) * imaginary[i];
        }
    }
}
