package edu.cnu.mdi.central.model;

/** The radial part of a wavefunction at one energy. */
public interface Wave {

    int l();

    double energy();

    /** Whether this is a bound state. */
    boolean isBound();

    Potential potential();

    /** The function u = rR. */
    double u(double r);

    /** The radial wavefunction R = u/r. */
    double value(double r);

    /** The outermost distance where the energy is above the effective potential, or 0 if there is none. */
    double turningPoint();
}
