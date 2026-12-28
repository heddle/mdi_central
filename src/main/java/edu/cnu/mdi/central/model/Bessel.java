package edu.cnu.mdi.central.model;

/**
 * The waves of a free particle, x j(x) and \u2212x y(x), for every angular momentum at one x. Far out they are the sine
 * and the cosine of x \u2212 l\u03c0/2.
 */
final class Bessel {

    /** Beyond this the second wave is so large that the first makes no difference to anything. */
    static final double HUGE = 1e140;

    final double x;
    final double[] sine;
    final double[] cosine;

    Bessel(double x, int most) {
        this.x = x;
        sine = new double[most + 1];
        cosine = new double[most + 1];
        cosine[0] = Math.cos(x);
        if (most > 0) {
            cosine[1] = Math.cos(x) / x + Math.sin(x);
        }
        for (int l = 1; l < most; l++) {
            double next = (2 * l + 1) / x * cosine[l] - cosine[l - 1];
            // Once it is this large it only grows.
            cosine[l + 1] = Math.abs(cosine[l]) >= HUGE ? HUGE : Math.min(HUGE, next);
        }
        // The first one dies away with l, so it has to be worked out from the top down.
        int top = (int) Math.max(most, x) + 20 + (int) Math.sqrt(40.0 * Math.max(most, x));
        double above = 0;
        double now = 1e-280;
        for (int l = top; l > 0; l--) {
            double below = (2 * l + 1) / x * now - above;
            above = now;
            now = below;
            if (l - 1 <= most) {
                sine[l - 1] = now;
            }
            if (Math.abs(now) > 1e100) {
                above *= 1e-200;
                now *= 1e-200;
                for (int i = l - 1; i <= most; i++) {
                    sine[i] *= 1e-200;
                }
            }
        }
        // Whichever of the first two is not close to zero sets the scale.
        double first = Math.sin(x);
        double scale = Math.abs(first) > 0.5 || x < 1 || most == 0 && first != 0 ? first / now
                : (first / x - Math.cos(x)) / above;
        for (int i = 0; i <= most; i++) {
            sine[i] *= scale;
        }
    }

    /** The slope of the first wave. */
    double sineSlope(int l) {
        return l == 0 ? Math.cos(x) : sine[l - 1] - l / x * sine[l];
    }

    /** The slope of the second wave. */
    double cosineSlope(int l) {
        return l == 0 ? -Math.sin(x) : cosine[l - 1] - l / x * cosine[l];
    }

    /** About how far the first wave is through its wiggles, as an angle that is zero at the center. */
    static double turned(int l, double x) {
        double nu = l + 0.5;
        return x <= nu ? 0 : Math.sqrt(x * x - nu * nu) - nu * Math.acos(nu / x) + Math.PI / 4;
    }
}
