package edu.cnu.mdi.central.model;

import java.util.List;

/** The kinds of central potential, with the numbers each one needs. */
public enum Kind {
    /** \u2212Ze\u00b2/r. */
    COULOMB("Coulomb", List.of(Value.CHARGE), new double[][] { { 1 }, { 20 }, { 1 } }),
    /** \u2212Ze\u00b2exp(\u2212r/\u03bb)/r. */
    SCREENED("Screened Coulomb", List.of(Value.CHARGE, Value.RANGE),
            new double[][] { { 1, 0.5 }, { 20, 20 }, { 1, 10 } }),
    /** A constant depth inside a radius, and zero outside. */
    WELL("Spherical well", List.of(Value.DEPTH, Value.RADIUS), new double[][] { { 20, 0.3 }, { 50, 4 }, { 25, 1 } }),
    /** Zero inside a radius, with a wall that nothing gets through. */
    BOX("Infinite spherical well", List.of(Value.RADIUS), new double[][] { { 0.5 }, { 5 }, { 1 } }),
    /** A bowl, m\u03c9\u00b2r\u00b2/2. */
    OSCILLATOR("Harmonic oscillator", List.of(Value.QUANTUM), new double[][] { { 1 }, { 10 }, { 1 } }),
    /** A well with a soft edge, as nucleons feel in a nucleus. */
    WOODS_SAXON("Woods\u2013Saxon", List.of(Value.DEPTH, Value.RADIUS, Value.SOFTNESS),
            new double[][] { { 20, 0.4, 0.04 }, { 50, 5, 0.65 }, { 25, 1.5, 0.15 } }),
    /** The same with a force that depends on the spin, for nucleons. */
    NUCLEUS("Nucleus, with spin", List.of(Value.DEPTH, Value.RADIUS, Value.SOFTNESS, Value.SPIN_ORBIT),
            new double[][] { null, { 50, 5, 0.65, 6 }, null }),
    /** \u2212\u03ba\u0127c/r + \u03c3r, between a heavy quark and its antiquark. */
    QUARKS("Quark and antiquark", List.of(Value.COUPLING, Value.TENSION, Value.REST),
            new double[][] { null, null, null, { 0.5, 0.9, 3 } });

    /** One number that describes a potential. */
    public enum Value {
        CHARGE("Charge Z", false, false, 1e-3, 1000),
        RANGE("Range \u03bb", false, true, 1e-3, 1e4),
        DEPTH("Depth V\u2080", true, false, 1e-3, 1e5),
        RADIUS("Radius R", false, true, 1e-3, 1e4),
        SOFTNESS("Edge width a", false, true, 1e-4, 1e3),
        SPIN_ORBIT("Spin\u2013orbit V\u209b", true, false, 1e-3, 100),
        COUPLING("Coupling \u03ba", false, false, 1e-3, 100),
        /** In energy for each unit of length. */
        TENSION("Tension \u03c3", true, false, 1e-3, 100),
        REST("Offset M\u2080", true, false, 1e-3, 1000),
        QUANTUM("Quantum \u0127\u03c9", true, false, 1e-4, 1e5);

        private final String title;
        private final boolean energy;
        private final boolean length;
        private final double least;
        private final double most;

        Value(String title, boolean energy, boolean length, double least, double most) {
            this.title = title;
            this.energy = energy;
            this.length = length;
            this.least = least;
            this.most = most;
        }

        public String title() {
            return title;
        }

        /** Whether it may be less than zero, which turns pull into push. */
        public boolean signed() {
            return this == CHARGE || this == DEPTH;
        }

        /** Whether it may have this value. */
        boolean allows(double value) {
            if (this == SPIN_ORBIT && value == 0) {
                return true;
            }
            double size = signed() ? Math.abs(value) : value;
            return size >= least && size <= most;
        }

        /** The unit it is given in, which may be empty. */
        public String unit(Units units) {
            return this == TENSION ? units.energy() + "/" + units.length() : energy ? units.energy() : length ? units.length() : "";
        }

        /** The smallest size it may have. */
        public double least() {
            return least;
        }

        public double most() {
            return most;
        }
    }

    private final String title;
    private final List<Value> values;
    private final double[][] usual;

    Kind(String title, List<Value> values, double[][] usual) {
        this.title = title;
        this.values = values;
        this.usual = usual;
    }

    /** What its numbers mean, in order. */
    public List<Value> needs() {
        return values;
    }

    /** Whether it makes sense in these units. */
    public boolean fits(Units units) {
        return units.ordinal() < usual.length && usual[units.ordinal()] != null;
    }

    /** The kinds that make sense in the given units. */
    public static List<Kind> in(Units units) {
        return java.util.Arrays.stream(values()).filter(k -> k.fits(units)).toList();
    }

    /** Whether it can be turned upside down. */
    boolean flips() {
        return values.get(0).signed() && this != NUCLEUS;
    }

    /** Whether its levels depend on the spin of the particle. */
    public boolean spins() {
        return this == NUCLEUS;
    }

    /** Handy numbers to start from. */
    public List<Double> usual(Units units) {
        return java.util.Arrays.stream(usual[units.ordinal()]).boxed().toList();
    }

    @Override
    public String toString() {
        return title;
    }
}
