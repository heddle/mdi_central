package edu.cnu.mdi.central.model;

/**
 * An energy level. All its states have the same energy in any central potential.
 *
 * @param l      the angular momentum
 * @param nodes  how many times the radial wave crosses zero on the way out
 * @param twoJ   twice the total angular momentum of a particle whose spin matters, or 0 if it does not
 * @param energy the energy
 */
public record Level(int l, int nodes, int twoJ, double energy) {

    public Level(int l, int nodes, double energy) {
        this(l, nodes, 0, energy);
    }

    private static final String LETTERS = "spdfghiklmnoqrtuv";

    /** The letter for an angular momentum: s, p, d, f and on through the alphabet. */
    public static String letter(int l) {
        return l < LETTERS.length() ? LETTERS.substring(l, l + 1) : "[" + l + "]";
    }

    /** Its name, such as 2p. Atomic physics counts n from l + 1, and others from 1. */
    public String name(Units units) {
        return (units == Units.NUCLEAR || units == Units.HADRON ? nodes + 1 : nodes + l + 1) + letter(l)
                + (twoJ == 0 ? "" : twoJ + "/2");
    }

    /** How many states share this energy because of the symmetry, counting spin only if it matters. */
    public int states() {
        return twoJ == 0 ? 2 * l + 1 : twoJ + 1;
    }

    /** How many particles with a spin of one half fit in. */
    public int room() {
        return twoJ == 0 ? 2 * states() : states();
    }

    /** Whether this is the level with the given numbers. */
    public boolean is(int otherL, int otherTwoJ, int otherNodes) {
        return l == otherL && twoJ == otherTwoJ && nodes == otherNodes;
    }
}
