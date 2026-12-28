package edu.cnu.mdi.central.view;

/** Information about the {@link BeamView}. */
final class BeamViewInfo extends Info {

    BeamViewInfo() {
        section("What it shows",
                "A beam comes from the left and meets the potential in the middle. This is the wave in a plane through the "
                        + "center.",
                "The circle is the radius of the potential, or its range if it has no edge.",
                "Whole wave is the beam and what is scattered together. Blue is above zero and orange is below.",
                "The bar at the top says which color stands for which value. Move the mouse over the picture to read the "
                        + "wave there, and turn the wheel to come closer.",
                "Scattered part leaves out the beam, so you see waves that spread out from the center.",
                "Chance |\u03c8|\u00b2 is where the particles are. It does not change with time.");
        section("What to look for",
                "Press Play to see the waves move. Those that come back make standing waves with the beam on the left.",
                "Inside a well the waves are shorter, because the particle is faster there.",
                "At high energy there is a shadow behind the potential. The scattered wave makes it by cancelling the beam, "
                        + "and that is why it is strong straight ahead.",
                "At low energy the scattered wave is the same in all directions.");
        section("How it is made",
                "The wave for each \u2113 is solved for, and they are added up with Legendre polynomials. The picture shows "
                        + "waves that have settled down, not a pulse.");
    }

    @Override
    public String getTitle() {
        return "Scattered Wave";
    }

    @Override
    public String getPurpose() {
        return "Shows a beam of particles going past the potential.";
    }
}
