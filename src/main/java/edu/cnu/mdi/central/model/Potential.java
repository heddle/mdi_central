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
        values = List.copyOf(values);
        for (int i = 0; i < values.size(); i++) {
            Kind.Value v = kind.needs().get(i);
            if (!v.allows(values.get(i))) {
                throw new IllegalArgumentException(v.title() + " must be from " + v.least() + " to " + v.most()
                        + (v.signed() ? ", or the same below zero." : "."));
            }
        }
        if (kind == Kind.WOODS_SAXON && !(values.get(2) >= SHARPEST * values.get(1) && values.get(2) <= values.get(1))) {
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
            case WOODS_SAXON -> -a / (1 + Math.exp((r - values.get(1)) / values.get(2)));
        };
    }

    /** The potential energy with the energy of going around added. */
    public double effective(int l, double r) {
        return at(r) + kinetic() * l * (l + 1) / (r * r);
    }

    /** The energy needed to get away, which is infinite if nothing can. */
    public double threshold() {
        return confines() ? Double.POSITIVE_INFINITY : 0;
    }

    public boolean confines() {
        return kind == Kind.BOX || kind == Kind.OSCILLATOR;
    }

    /** Whether it pushes the particle away. */
    public boolean repels() {
        return kind.needs().get(0).signed() && values.get(0) < 0;
    }

    /** The same potential turned upside down, if that is allowed. */
    public Potential flipped() {
        return kind.needs().get(0).signed() ? with(0, -values.get(0)) : this;
    }

    /** How far it reaches, in a rough way: its radius or its range. */
    public double range() {
        return kind == Kind.SCREENED ? values.get(1) : size();
    }

    /** Where the wall is, or infinity if there is none. */
    public double wall() {
        return kind == Kind.BOX ? values.get(0) : Double.POSITIVE_INFINITY;
    }

    /** A length that is typical of it. If it jumps anywhere, this is where. */
    public double size() {
        return switch (kind) {
            case COULOMB -> bohr();
            case SCREENED -> Math.min(bohr(), values.get(1));
            case WELL, WOODS_SAXON -> values.get(1);
            case BOX -> values.get(0);
            case OSCILLATOR -> Math.sqrt(2 * kinetic() / values.get(0));
        };
    }

    private double bohr() {
        return 2 * kinetic() / (Math.abs(values.get(0)) * units.coulomb());
    }
}
