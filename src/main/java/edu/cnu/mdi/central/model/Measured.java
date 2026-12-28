package edu.cnu.mdi.central.model;

/**
 * An energy that was measured, to compare with a level.
 *
 * @param name   what it is called
 * @param l      the angular momentum
 * @param nodes  how many zeros the radial wave of the level has
 * @param twoJ   twice the total angular momentum if the spin matters, or 0
 * @param energy the energy
 */
public record Measured(String name, int l, int nodes, int twoJ, double energy) {

    public Measured {
        if (name == null || l < 0 || l > Radial.MOST_L || nodes < 0 || nodes > 100
                || twoJ != 0 && Math.abs(twoJ - 2 * l) != 1 || !Double.isFinite(energy)) {
            throw new IllegalArgumentException("A measured level is not described well.");
        }
    }
}
