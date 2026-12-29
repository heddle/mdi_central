package edu.cnu.mdi.central.view;

/** Information about the {@link OrbitalView}. */
final class OrbitalViewInfo extends Info {

    OrbitalViewInfo() {
        section("Look around",
                "Drag to turn it, and use the wheel to come closer. The Image menu saves a picture.",
                "The particle is found inside the surface with the chance shown by Holds. Everywhere on the surface it "
                        + "is equally likely to be found.",
                "The surface is not an edge. The wave goes on outside it, fading away, and another choice of Holds gives "
                        + "another surface. Nothing in an atom marks a place where it ends.",
                "Blue is where the wavefunction is positive, and orange where it is negative. Green and purple are for "
                        + "+i and \u2212i.",
                "Cut open takes away the front half, to show what is inside.");
        section("Choose a state",
                "Each level has 2\u2113 + 1 states with the same energy. Lobes gives the real ones that chemists draw, such "
                        + "as px. Definite m gives those that go around the z axis.",
                "A state with a definite m has the same chance all the way around the z axis. Its color goes through "
                        + "every phase m times on the way.",
                "The two kinds describe the same level: each is a sum of states of the other kind.");
        section("Let it move",
                "One state on its own does not move, because only its phase changes with time.",
                "Mix with adds an equal part of a second state. If its energy is different, the two get in and out of "
                        + "step, and the cloud moves. Press Play, or drag the slider through one period.",
                "The period is h divided by the difference between the energies. Light that an atom gives off when it "
                        + "goes from one level to the other has the same period.");
    }

    @Override
    public String getTitle() {
        return "Orbital";
    }

    @Override
    public String getPurpose() {
        return "Shows where the particle is likely to be found in three dimensions, and how that changes with time.";
    }
}
