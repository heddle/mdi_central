package edu.cnu.mdi.central.view;

/** Information about the {@link RadialView}. */
final class RadialViewInfo extends Info {

    RadialViewInfo() {
        section("Look at a level",
                "Click a level in the top plot, or press Lower and Higher. Levels shows those of every \u2113 at once.",
                "The top plot has the potential V, dashed, and the effective potential, which adds the energy of going "
                        + "around. Its levels are those of the \u2113 you chose.",
                "The middle plot is u = rR, where R is the radial part of the wavefunction.",
                "Bottom plot shows R, or u\u00b2, which is the chance of being found at each distance. The shaded part is "
                        + "where E is below the effective potential, where a classical particle could never be.");
        section("Try an energy of your own",
                "Drag the energy line in the top plot, or type a number.",
                "Orange is a trial. It obeys the equation and starts well at the center, but it runs away far out "
                        + "unless the energy is a level. Watch which way it runs as you pass one.",
                "Nearest level jumps to the closest level.");
        section("Change the potential",
                "Choose a kind, then move the sliders or type numbers.",
                "Mass is the reduced mass if the center is free to move.",
                "Undo with " + MENU_KEY + "+Z and redo with " + MENU_KEY + "+Shift+Z. File > Save Potential keeps "
                        + "your own.");
        section("Scattering",
                "Above zero energy the particle gets away. Drag the energy line there, or type an energy, and open Cross "
                        + "Sections and Scattered Wave from the Views menu.",
                "The wave is then green. The dashed line is the wave without the potential. Far out the two differ only by a "
                        + "shift, and that is all a detector far away can learn.",
                "Pushes away turns a Coulomb potential or a well upside down.");
        section("Names of levels",
                "The letter gives \u2113: s, p, d, f, g, h, i for 0 to 6. The number of nodes is how often R crosses zero.",
                "With eV or natural units, the number in front is n = nodes + \u2113 + 1, as in atomic physics. With MeV it is "
                        + "nodes + 1, as in nuclear physics. The lowest p level is 2p in an atom and 1p in a nucleus.");
        section("The physics",
                "In any central potential the wavefunction is R(r) times a spherical harmonic, and u = rR obeys "
                        + "\u2212(\u0127\u00b2/2m)u\u2033 + [V + \u0127\u00b2\u2113(\u2113 + 1)/2mr\u00b2]u = Eu. That is the equation in one "
                        + "dimension, with u = 0 at the center.",
                "The extra term is the centrifugal barrier, and it keeps states with more \u2113 away from the center.",
                "The program steps out evenly in the logarithm of r, which deals with the center and with states that "
                        + "reach very far out. It counts nodes to be sure that it misses no level.",
                "Levels up to \u2113 = 6 are found. Any that are left out lie above all of those shown.");
    }

    @Override
    public String getTitle() {
        return "Potential and Radial Wave";
    }

    @Override
    public String getPurpose() {
        return "Solves the Schr\u00f6dinger equation for a particle whose potential energy depends only on its distance "
                + "from the center.";
    }
}
