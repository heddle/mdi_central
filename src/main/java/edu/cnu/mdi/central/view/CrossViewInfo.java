package edu.cnu.mdi.central.view;

/** Information about the {@link CrossView}. */
final class CrossViewInfo extends Info {

    CrossViewInfo() {
        section("What it shows",
                "The cross section is the area of the beam that the potential seems to block. The upper plot has it against "
                        + "energy, in all and for the \u2113 chosen in the main view.",
                "The lower plot is for the energy shown. It gives the cross section for each direction, per unit of solid "
                        + "angle. 0 degrees is straight ahead and 180 is straight back.");
        section("Compared with classical physics",
                "The dashed line is \u03c0R\u00b2, the area of the disk that a bullet would see. It is shown for a square well or "
                        + "hill, whose edge turns every classical particle that meets it.",
                "A force that fades away with distance turns even those that pass far off, if only a little. The classical "
                        + "area is then infinite, so there is no line.",
                "Even at high energy the quantum cross section does not have to come down to the line. For a hard ball it "
                        + "goes to twice that, because the shadow counts too.");
        section("What to do",
                "Click or drag in the upper plot to change the energy. You can also drag the energy line above zero in the "
                        + "main view.",
                "Choose Phase shift to see how far the potential moves each wave. Type another energy after \u201cup to\u201d "
                        + "to see more or less.",
                "Born adds the Born approximation, which takes the potential to be weak. See where it is right.");
        section("Phase shifts",
                "Far out, the wave for each \u2113 is a sine. The potential can only move it in or out, by the phase shift "
                        + "\u03b4. A pull gives a shift above zero, and a push gives one below.",
                "Each \u2113 gives a cross section of (4\u03c0/k\u00b2)(2\u2113 + 1)sin\u00b2\u03b4.",
                "At zero energy \u03b4 is \u03c0 times the number of levels bound at that \u2113. This is Levinson's theorem.",
                "A narrow peak where \u03b4 climbs through about half of \u03c0 is a resonance: the particle stays inside "
                        + "the centrifugal barrier for a while.");
        section("The scattering length",
                "It tells all there is to know about very slow particles, whose cross section is 4\u03c0 times its square.",
                "It is the radius of a hard ball that would do the same. It is very large when a level is only just bound "
                        + "(above zero) or only just not (below zero).");
        section("Where the measured numbers come from",
                "Neutron and proton scattering lengths: R. Machleidt, Phys. Rev. C 63, 024001 (2001), table of measured "
                        + "values and references there.",
                "20.5 b for slow neutrons on free protons is a quarter of the 82.03 b for bound ones in the NIST table of "
                        + "neutron scattering lengths and cross sections.");
        section("The Coulomb potential",
                "It reaches so far that every particle is turned a little, and the total is infinite. The lower plot is "
                        + "Rutherford's formula, which happens to be the same in classical and in quantum physics.");
    }

    @Override
    public String getTitle() {
        return "Cross Sections";
    }

    @Override
    public String getPurpose() {
        return "Shows how much of a beam is scattered, and where to.";
    }
}
