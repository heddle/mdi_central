package edu.cnu.mdi.central.model;

import java.util.List;

/**
 * A potential energy that depends only on the distance from the center, and the particle in it.
 *
 * @param units  the units of everything here
 * @param mass   the mass, or the reduced mass if the center is not held still
 * @param kind   the shape
 * @param values the numbers that the shape needs, in the order of {@link Kind#needs()}
 */
public record Potential(Units units, double mass, Kind kind, List<Double> values) {

    /** The softest edge that a Woods-Saxon well can have, and the sharpest, as a share of its radius. */
    private static final double SHARPEST = 0.02;
    /** In GeV fm. */
    private static final double HBAR_C = 0.1973269804;
    /** The square of the Compton wavelength of a pion over 2\u03c0, in fm\u00b2. */
    private static final double PION = 2.0;

    public Potential {
        if (units == null || kind == null || values == null) {
            throw new IllegalArgumentException("The units, the kind or the values are missing.");
        }
        if (!(mass >= 1e-3 && mass <= 1e5)) {
            throw new IllegalArgumentException("The mass must be from 0.001 to 100000.");
        }
        if (values.size() != kind.needs().size() || values.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException(kind + " needs " + kind.needs().size() + " values.");
        }
        if (!kind.fits(units)) {
            throw new IllegalArgumentException(kind + " is not offered in " + units + ".");
        }
        values = List.copyOf(values);
        for (int i = 0; i < values.size(); i++) {
            Kind.Value v = kind.needs().get(i);
            if (!v.allows(values.get(i)) || values.get(i) < 0 && !kind.flips()) {
                throw new IllegalArgumentException(v.title() + " must be from " + v.least() + " to " + v.most()
                        + (v.signed() && kind.flips() ? ", or the same below zero." : "."));
            }
        }
        if ((kind == Kind.WOODS_SAXON || kind == Kind.NUCLEUS) && !(values.get(2) >= SHARPEST * values.get(1) && values.get(2) <= values.get(1))) {
            throw new IllegalArgumentException("The edge width must be from " + SHARPEST + " to 1 times the radius.");
        }
    }

    /** The usual example of a kind. */
    public static Potential usual(Units units, Kind kind) {
        return new Potential(units, 1, kind, kind.usual(units));
    }

    /** The same with one number changed. */
    public Potential with(int which, double value) {
        List<Double> changed = new java.util.ArrayList<>(values);
        changed.set(which, value);
        return new Potential(units, mass, kind, changed);
    }

    /** The constant h-bar squared over 2m. */
    public double kinetic() {
        return units.kinetic() / mass;
    }

    /** The potential energy at a distance above zero. */
    public double at(double r) {
        double a = values.get(0);
        return switch (kind) {
            case COULOMB -> -a * units.coulomb() / r;
            case SCREENED -> -a * units.coulomb() * Math.exp(-r / values.get(1)) / r;
            case WELL -> r < values.get(1) ? -a : 0;
            case BOX -> r < a ? 0 : Double.POSITIVE_INFINITY;
            case OSCILLATOR -> a * a * r * r / (4 * kinetic());
            case WOODS_SAXON, NUCLEUS -> -a / (1 + Math.exp((r - values.get(1)) / values.get(2)));
            case QUARKS -> values.get(2) - a * HBAR_C / r + values.get(1) * r;
        };
    }

    /**
     * The extra potential energy for a spin of one half, for each unit of twice L\u00b7S. It is the usual form in nuclear
     * physics, V\u209b(\u0127/m\u03c0c)\u00b2(1/r)df/dr with f the shape of the well, and it pulls when the spin goes the same way
     * round as the particle.
     */
    public double spin(double r) {
        if (!kind.spins()) {
            return 0;
        }
        double soft = values.get(2);
        double x = (r - values.get(1)) / soft;
        double edge = 1 / (2 + Math.exp(x) + Math.exp(-x));
        return -values.get(3) * PION * edge / (soft * r);
    }

    /** Twice L\u00b7S for a spin of one half, given twice j, or 0 if j is 0, which stands for no spin. */
    public static int turning(int l, int twoJ) {
        return twoJ == 0 ? 0 : twoJ > 2 * l ? l : -l - 1;
    }

    /** The potential energy of one l and j with the energy of going around added. */
    public double effective(int l, int twoJ, double r) {
        return at(r) + turning(l, twoJ) * spin(r) + kinetic() * l * (l + 1) / (r * r);
    }

    /** The same without spin. */
    public double effective(int l, double r) {
        return effective(l, 0, r);
    }

    /** The energy needed to get away, which is infinite if nothing can. */
    public double threshold() {
        return confines() ? Double.POSITIVE_INFINITY : 0;
    }

    public boolean confines() {
        return kind == Kind.BOX || kind == Kind.OSCILLATOR || kind == Kind.QUARKS;
    }

    /** Whether scattering is worked out for it. That is not so for anything with spin. */
    public boolean scatters() {
        return !confines() && !kind.spins();
    }

    /** Whether it can be turned upside down. */
    public boolean canFlip() {
        return kind.flips();
    }

    /** Whether it pushes the particle away. */
    public boolean repels() {
        return kind.flips() && values.get(0) < 0;
    }

    /** The same potential turned upside down, if that is allowed. */
    public Potential flipped() {
        return kind.flips() ? with(0, -values.get(0)) : this;
    }

    /** How far it reaches, in a rough way: its radius or its range. */
    public double range() {
        return kind == Kind.SCREENED ? values.get(1) : size();
    }

    /** Where the wall is, or infinity if there is none. */
    public double wall() {
        return kind == Kind.BOX ? values.get(0) : Double.POSITIVE_INFINITY;
    }

    /**
     * The cross section for a classical particle, or NaN if there is none to give. An edge turns every particle that
     * meets it, so it is the area of the disk. A potential that fades away turns a little every particle that passes,
     * however far off, so the area is infinite.
     */
    public double classicalCrossSection() {
        return kind == Kind.WELL ? Math.PI * size() * size() : Double.NaN;
    }

    /** A length that is typical of it. If it jumps anywhere, this is where. */
    public double size() {
        return switch (kind) {
            case COULOMB -> bohr();
            case SCREENED -> Math.min(bohr(), values.get(1));
            case WELL, WOODS_SAXON, NUCLEUS -> values.get(1);
            // Whichever is smaller of what the pull and the string would give alone.
            case QUARKS -> Math.min(2 * kinetic() / (values.get(0) * HBAR_C), Math.cbrt(kinetic() / values.get(1)));
            case BOX -> values.get(0);
            case OSCILLATOR -> Math.sqrt(2 * kinetic() / values.get(0));
        };
    }

    private double bohr() {
        return 2 * kinetic() / (Math.abs(values.get(0)) * units.coulomb());
    }
}
