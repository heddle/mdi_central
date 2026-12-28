package edu.cnu.mdi.central.model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

/**
 * A potential with what is being looked at in it, as saved in a file.
 *
 * @param title     its name, or empty
 * @param notes     what to do with it, or empty
 * @param potential the potential
 * @param l         the angular momentum
 * @param nodes     how many zeros the radial wave of the level shown has, or -1 to show a trial energy
 * @param energy    the energy tried, used if there is no level
 * @param chance    whether to show the chance of each distance under the wave, instead of R
 * @param orbital   how the state looks in three dimensions, or null if that is not what the study is about
 * @param scatter   how scattering is shown, or null if that is not what the study is about
 */
public record Study(String title, String notes, Potential potential, int l, int nodes, double energy, boolean chance,
        Orbital orbital, Scatter scatter) {

    public static final int VERSION = 1;
    public static final int LABS = 24;
    /** The number of nodes that stands for a trial energy. */
    public static final int TRIAL = -1;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public Study {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(notes, "notes");
        Objects.requireNonNull(potential, "potential");
        if (l < 0 || l > Radial.MOST_L) {
            throw new IllegalArgumentException("The angular momentum must be from 0 to " + Radial.MOST_L + ".");
        }
        if (nodes < TRIAL || nodes > 100) {
            throw new IllegalArgumentException("The number of nodes must be from 0 to 100.");
        }
        if (!Double.isFinite(energy)) {
            throw new IllegalArgumentException("The energy is not a sensible number.");
        }
    }

    public Study withPotential(Potential next) {
        return new Study(title, notes, next, l, nodes, energy, chance, orbital, scatter);
    }

    public Study showing(int newL, int newNodes, double newEnergy) {
        return new Study(title, notes, potential, newL, newNodes, newEnergy, chance, orbital, scatter);
    }

    public Study withChance(boolean show) {
        return new Study(title, notes, potential, l, nodes, energy, show, orbital, scatter);
    }

    public Study withOrbital(Orbital next) {
        return new Study(title, notes, potential, l, nodes, energy, chance, next, scatter);
    }

    public Study withScatter(Scatter next) {
        return new Study(title, notes, potential, l, nodes, energy, chance, orbital, next);
    }

    /** What a file holds. Fields that are missing stay null. */
    private static final class Data {
        Integer version;
        String title;
        String notes;
        Units units;
        Double mass;
        Kind kind;
        List<Double> values;
        Integer l;
        Integer nodes;
        Double energy;
        Boolean chance;
        Seen orbital;
        Beams scatter;
    }

    private static final class Beams {
        Double top;
        Scatter.Curve curve;
        Boolean born;
        Scatter.Show show;
    }

    private static Beams beams(Scatter scatter) {
        if (scatter == null) {
            return null;
        }
        Beams b = new Beams();
        b.top = scatter.top() == 0 ? null : scatter.top();
        b.curve = scatter.curve();
        b.born = scatter.born() ? true : null;
        b.show = scatter.show();
        return b;
    }

    private static Scatter scatter(Beams b) {
        return b == null ? null : new Scatter(b.top == null ? 0 : b.top,
                Objects.requireNonNullElse(b.curve, Scatter.USUAL.curve()), Boolean.TRUE.equals(b.born),
                Objects.requireNonNullElse(b.show, Scatter.USUAL.show()));
    }

    private static final class Seen {
        Integer m;
        Boolean lobes;
        Double share;
        Boolean cut;
        Other mix;
    }

    private static final class Other {
        int l;
        int nodes;
        int m;
    }

    private static Seen seen(Orbital orbital) {
        if (orbital == null) {
            return null;
        }
        Seen seen = new Seen();
        seen.m = orbital.m();
        seen.lobes = orbital.lobes();
        seen.share = orbital.share();
        seen.cut = orbital.cut() ? true : null;
        if (orbital.mix() != null) {
            seen.mix = new Other();
            seen.mix.l = orbital.mix().l();
            seen.mix.nodes = orbital.mix().nodes();
            seen.mix.m = orbital.mix().m();
        }
        return seen;
    }

    private static Orbital orbital(Seen s) {
        return s == null ? null : new Orbital(s.m == null ? 0 : s.m, !Boolean.FALSE.equals(s.lobes),
                s.share == null ? Orbital.USUAL.share() : s.share, Boolean.TRUE.equals(s.cut),
                s.mix == null ? null : new Orbital.Mix(s.mix.l, s.mix.nodes, s.mix.m));
    }

    public String toJson() {
        Data d = new Data();
        d.version = VERSION;
        d.title = title;
        d.notes = notes;
        d.units = potential.units();
        d.mass = potential.mass();
        d.kind = potential.kind();
        d.values = potential.values();
        d.l = l;
        if (nodes == TRIAL) {
            d.energy = energy;
        } else {
            d.nodes = nodes;
        }
        d.chance = chance ? true : null;
        d.orbital = seen(orbital);
        d.scatter = beams(scatter);
        return GSON.toJson(d) + "\n";
    }

    /** Reads a study, giving the reason in the exception if it cannot. */
    public static Study fromJson(String json) throws IOException {
        try {
            Data d = GSON.fromJson(json, Data.class);
            if (d == null || d.version == null) {
                throw new IOException("This is not a saved potential.");
            }
            if (d.version != VERSION) {
                throw new IOException("This was saved by a newer version of the program.");
            }
            Potential v = new Potential(d.units == null ? Units.NATURAL : d.units, d.mass == null ? 1 : d.mass, d.kind,
                    d.values);
            return new Study(Objects.requireNonNullElse(d.title, ""), Objects.requireNonNullElse(d.notes, ""), v,
                    d.l == null ? 0 : d.l, d.nodes != null ? d.nodes : d.energy == null ? 0 : TRIAL,
                    d.energy == null ? 0 : d.energy, Boolean.TRUE.equals(d.chance),
                    orbital(d.orbital), scatter(d.scatter));
        } catch (JsonParseException e) {
            throw new IOException("The file is not valid JSON.", e);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    public static Study read(Path file) throws IOException {
        if (Files.size(file) > 1_000_000) {
            throw new IOException("This is not a saved potential.");
        }
        return fromJson(Files.readString(file));
    }

    public void write(Path file) throws IOException {
        Files.writeString(file, toJson());
    }

    /** One of the labs that come with the program, counting from 1. */
    public static Study lab(int number) {
        String name = "/labs/lab-" + number + ".json";
        try (InputStream in = Study.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException(name + " is missing");
            }
            return fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(name + ": " + e.getMessage(), e);
        }
    }
}
