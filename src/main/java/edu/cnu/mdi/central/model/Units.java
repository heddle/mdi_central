package edu.cnu.mdi.central.model;

/** The units that lengths and energies are given in. */
public enum Units {
    /** For atoms: energies in eV, lengths in nm and masses in electron masses. */
    ATOMIC("eV and nm", "eV", "nm", "electron masses", 0.0380998212, 1.4399645),
    /** For nuclei: energies in MeV, lengths in fm and masses in nucleon masses. */
    NUCLEAR("MeV and fm", "MeV", "fm", "nucleon masses", 20.735530, 1.4399645),
    /** Dimensionless, with h-bar = m = e = 1. Energies are then in hartrees and lengths in Bohr radii. */
    NATURAL("\u0127 = m = e = 1", "", "", "", 0.5, 1);

    private final String title;
    private final String energy;
    private final String length;
    private final String mass;
    private final double kinetic;
    private final double coulomb;

    Units(String title, String energy, String length, String mass, double kinetic, double coulomb) {
        this.title = title;
        this.energy = energy;
        this.length = length;
        this.mass = mass;
        this.kinetic = kinetic;
        this.coulomb = coulomb;
    }

    public String energy() {
        return energy;
    }

    public String length() {
        return length;
    }

    public String mass() {
        return mass;
    }

    /** The constant h-bar squared over 2m, for a mass of 1. */
    public double kinetic() {
        return kinetic;
    }

    /** The size of the potential energy of two unit charges, times their distance. */
    public double coulomb() {
        return coulomb;
    }

    @Override
    public String toString() {
        return title;
    }
}
