package edu.cnu.mdi.central.model;

import java.util.Objects;

/**
 * How scattering is shown.
 *
 * @param top   the highest energy in the plot, or 0 for a handy one. One that is too high counts as the highest there is.
 * @param curve what is plotted against energy
 * @param born  whether to show the Born approximation as well
 * @param show  what the picture of the wave shows
 */
public record Scatter(double top, Curve curve, boolean born, Show show) {

    /** What can be plotted against energy. */
    public enum Curve {
        LINEAR("Cross section"), LOG("Cross section, log"), SHIFTS("Phase shift");

        private final String title;

        Curve(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    /** What a picture of the wave can show. */
    public enum Show {
        WHOLE("Whole wave"), SCATTERED("Scattered part"), CHANCE("Chance |\u03c8|\u00b2");

        private final String title;

        Show(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    public static final Scatter USUAL = new Scatter(0, Curve.LINEAR, false, Show.WHOLE);

    public Scatter {
        Objects.requireNonNull(curve, "curve");
        Objects.requireNonNull(show, "show");
        if (!(top >= 0 && top < Double.POSITIVE_INFINITY)) {
            throw new IllegalArgumentException("The highest energy must be above zero.");
        }
    }

    /** The highest energy to show for a potential that lets particles get away. */
    public double topFor(Potential v) {
        return top == 0 ? Scattering.usualEnergy(v) : Math.min(top, Scattering.mostEnergy(v));
    }

    public Scatter withTop(double next) {
        return new Scatter(next, curve, born, show);
    }

    public Scatter withCurve(Curve next) {
        return new Scatter(top, next, born, show);
    }

    public Scatter withBorn(boolean next) {
        return new Scatter(top, curve, next, show);
    }

    public Scatter withShow(Show next) {
        return new Scatter(top, curve, born, next);
    }
}
