package edu.cnu.mdi.central.view;

/** Information about the {@link AveragesView}. */
final class AveragesViewInfo extends Info {

    AveragesViewInfo() {
        section("What it shows",
                "These are averages over many measurements on particles in the state shown.",
                "The kinetic energy has two parts: moving in and out, and going around. The second is "
                        + "\u0127\u00b2\u2113(\u2113 + 1)/2m times the average of 1/r\u00b2. With \u27e8V\u27e9 they add up to E.",
                "Most probable distance is the highest point of u\u00b2. For hydrogen, books call it the most probable radius. "
                        + "It is not the average distance, because u\u00b2 has a long tail.",
                "Only s states can be found right at the center. The chance per volume there is R(0)\u00b2/4\u03c0.",
                "Where E < effective V is the chance of being where a classical particle could never go.");
        section("Worth checking",
                "In a Coulomb potential, \u27e8V\u27e9 is 2E in every state. In an oscillator it is E/2. This is the virial "
                        + "theorem.");
    }

    @Override
    public String getTitle() {
        return "Averages";
    }

    @Override
    public String getPurpose() {
        return "Gives the average energies and distances in the state shown.";
    }
}
