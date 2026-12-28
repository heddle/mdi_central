package edu.cnu.mdi.central.model;

/** The units that lengths and energies are given in. */
public enum Units {
    /** For atoms: energies in eV, lengths in nm and masses in electron masses. Times are in fs. */
    ATOMIC("eV and nm", "eV", "nm", "electron masses", 0.0380998212, 1.4399645, "fs", 0.6582119569),
    /**
     * For nuclei: energies in MeV, lengths in fm and masses in nucleon masses. Times are in
     * zs, which is 1e-21 s. */
    NUCLEAR("MeV and fm", "MeV", "fm", "nucleon masses", 20.735530, 1.4399645, "zs", 0.6582119569),
    /** Dimensionless, with h-bar = m = e = 1. Energies are then in hartrees and lengths in Bohr radii. */
    NATURAL("\u0127 = m = e = 1", "", "", "", 0.5, 1, "", 1),
    /** For quarks: energies in GeV, lengths in fm and masses in GeV/c\u00b2. Times are in ys, which is 1e-24 s. */
    HADRON("GeV and fm", "GeV", "fm", "GeV/c\u00b2", 0.0194689686, 0.0014399645, "ys", 0.6582119569);

    private final String title;
    private final String energy;
    private final String length;
    private final String mass;
    private final double kinetic;
    private final double coulomb;
    private final String time;
    private final double hbar;

    Units(String title, String energy, String length, String mass, double kinetic, double coulomb,
            String time, double hbar) {
        this.title = title;
        this.energy = energy;
        this.length = length;
        this.mass = mass;
        this.kinetic = kinetic;
        this.coulomb = coulomb;
        this.time = time;
        this.hbar = hbar;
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

    public String time() {
        return time;
    }

    /** The constant h-bar, as energy times time. */
    public double hbar() {
        return hbar;
    }

    @Override
    public String toString() {
        return title;
    }
}
