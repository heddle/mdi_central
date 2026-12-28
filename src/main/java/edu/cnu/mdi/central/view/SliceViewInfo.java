package edu.cnu.mdi.central.view;

/** Information about the {@link SliceView}. */
final class SliceViewInfo extends Info {

    SliceViewInfo() {
        section("What it shows",
                "The wavefunction in a plane through the center, for the same state and the same time as in Orbital.",
                "Stronger color means a larger wavefunction. White is zero, so nodes show up as white lines and rings.",
                "The color gives the phase, as in the ring at the side: blue is positive and orange is negative.",
                "The gray line is where the surface in Orbital goes through the plane.");
        section("What to look for",
                "Count the rings and the straight lines where the wave is zero. For lobes in an atom there are "
                        + "n \u2212 1 surfaces like that in all, though one plane may not go through every one.",
                "Some states, such as pz, are zero everywhere in one of the planes.");
    }

    @Override
    public String getTitle() {
        return "Slice";
    }

    @Override
    public String getPurpose() {
        return "Shows the inside of an orbital.";
    }
}
