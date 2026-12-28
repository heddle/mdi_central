package edu.cnu.mdi.central.model;

/**
 * An energy level. Its 2l + 1 states have the same energy in any central potential.
 *
 * @param l      the angular momentum
 * @param nodes  how many times the radial wave crosses zero on the way out
 * @param energy the energy
 */
public record Level(int l, int nodes, double energy) {

    private static final String LETTERS = "spdfghiklmnoqrtuv";

    /** The letter for an angular momentum: s, p, d, f and on through the alphabet. */
    public static String letter(int l) {
        return l < LETTERS.length() ? LETTERS.substring(l, l + 1) : "[" + l + "]";
    }

    /** Its name, such as 2p. Atomic physics counts n from l + 1, and nuclear physics from 1. */
    public String name(Units units) {
        return (units == Units.NUCLEAR ? nodes + 1 : nodes + l + 1) + letter(l);
    }

    /** How many states share this energy because of the symmetry, without counting spin. */
    public int states() {
        return 2 * l + 1;
    }
}
