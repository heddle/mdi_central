package edu.cnu.mdi.central.view;

/** Information about the {@link LevelsView}. */
final class LevelsViewInfo extends Info {

    LevelsViewInfo() {
        section("How to use it",
                "Each column has the levels of one \u2113. Click a level to see its wave.",
                "The level shown is thick. Others with the same energy turn blue too.",
                "Even spacing shows only the order of the levels, which helps when they are crowded together.",
                "Shells marks each gap that is clearly wider than those around it. The number is how many neutrons, or "
                        + "other particles with a spin of one half, fit in the levels below it.",
                "In a nucleus with spin, levels with j = \u2113 + 1/2 are on the left of a column and those with "
                        + "j = \u2113 \u2212 1/2 on the right.",
                "Circles are measured energies, in the labs that have them.");
        section("What to look for",
                "Every level has 2\u2113 + 1 states, one for each m, because the potential looks the same from every side. "
                        + "That is so for any central potential.",
                "In a Coulomb potential, levels with the same n also agree, whatever their \u2113. In a harmonic oscillator, "
                        + "every second column lines up. Both have an extra symmetry, and almost any change to the "
                        + "potential spoils it.",
                "For the same number of nodes, more \u2113 always means more energy, unless the spin matters.",
                "The spin\u2013orbit force pulls the levels with more j down, by more for more \u2113. That is what makes "
                        + "the magic numbers 28, 50, 82 and 126.");
        section("Where the measured energies come from",
                "Deuteron: C. van der Leun and C. Alderliesten, Nucl. Phys. A 380, 261 (1982).",
                "Lead: the neutron separation energies of lead-208 and lead-209, and the levels of lead-207 and lead-209, "
                        + "in the Evaluated Nuclear Structure Data File (ENSDF), National Nuclear Data Center.",
                "Charmonium and bottomonium: F. Takahashi et al. (Particle Data Group), Int. J. Mod. Phys. A 41, 2630011 "
                        + "(2026).",
                "The README has the details of each.");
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
