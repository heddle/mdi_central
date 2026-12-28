package edu.cnu.mdi.central.model;

/**
 * Which state of a level is shown in three dimensions, and how.
 *
 * @param m     which of the 2l + 1 states, from -l to l. One that is too large for the level counts as the nearest.
 * @param lobes true for the real states with lobes, such as px, or false for those with a definite m
 * @param share the chance of finding the particle inside the surface drawn
 * @param cut   whether to cut the surface open
 * @param mix   a second state to mix in equally, or null
 */
public record Orbital(int m, boolean lobes, double share, boolean cut, Mix mix) {

    public static final double LEAST_SHARE = 0.1;
    public static final double MOST_SHARE = 0.95;
    public static final Orbital USUAL = new Orbital(0, true, 0.8, false, null);

    /** A state of another level. */
    public record Mix(int l, int nodes, int m, int twoJ) {

        public Mix(int l, int nodes, int m) {
            this(l, nodes, m, 0);
        }

        public Mix {
            if (l < 0 || l > Radial.MOST_L || nodes < 0 || nodes > 100 || Math.abs(m) > l
                    || twoJ != 0 && Math.abs(twoJ - 2 * l) != 1) {
                throw new IllegalArgumentException("The state to mix in does not exist.");
            }
        }
    }

    public Orbital {
        if (Math.abs(m) > Radial.MOST_L) {
            throw new IllegalArgumentException("m must be from -" + Radial.MOST_L + " to " + Radial.MOST_L + ".");
        }
        if (!(share >= LEAST_SHARE && share <= MOST_SHARE)) {
            throw new IllegalArgumentException("The share must be from " + LEAST_SHARE + " to " + MOST_SHARE + ".");
        }
    }

    public Orbital withM(int next) {
        return new Orbital(next, lobes, share, cut, mix);
    }

    public Orbital withLobes(boolean next) {
        return new Orbital(m, next, share, cut, mix);
    }

    public Orbital withShare(double next) {
        return new Orbital(m, lobes, next, cut, mix);
    }

    public Orbital withCut(boolean next) {
        return new Orbital(m, lobes, share, next, mix);
    }

    public Orbital withMix(Mix next) {
        return new Orbital(m, lobes, share, cut, next);
    }
}
