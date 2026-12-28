package edu.cnu.mdi.central.view;

/** Information about the {@link LevelsView}. */
final class LevelsViewInfo extends Info {

    LevelsViewInfo() {
        section("How to use it",
                "Each column has the levels of one \u2113. Click a level to see its wave.",
                "The level shown is thick. Others with the same energy turn blue too.",
                "Even spacing shows only the order of the levels, which helps when they are crowded together.");
        section("What to look for",
                "Every level has 2\u2113 + 1 states, one for each m, because the potential looks the same from every side. "
                        + "That is so for any central potential.",
                "In a Coulomb potential, levels with the same n also agree, whatever their \u2113. In a harmonic oscillator, "
                        + "every second column lines up. Both have an extra symmetry, and almost any change to the "
                        + "potential spoils it.",
                "For the same number of nodes, more \u2113 always means more energy.");
    }

    @Override
    public String getTitle() {
        return "Levels";
    }

    @Override
    public String getPurpose() {
        return "Shows every level by its angular momentum, and which ones share an energy.";
    }
}
