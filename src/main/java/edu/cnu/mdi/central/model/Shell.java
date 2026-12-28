package edu.cnu.mdi.central.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A wide gap between levels, where a nucleus or an atom is especially hard to change.
 *
 * @param count how many particles with a spin of one half fill all the levels below it
 * @param low   the energy of the last level below it
 * @param high  the energy of the first level above it
 */
public record Shell(int count, double low, double high) {

    /** How much wider a gap must be than the average of itself and the two on each side. */
    private static final double WIDE = 1.3;

    /**
     * The gaps that are clearly wider than those around them. If levels with different l share their energy, as in
     * hydrogen, the levels form shells already and it is every gap.
     *
     * @param levels all the levels, lowest first, with none left out
     */
    public static List<Shell> of(List<Level> levels) {
        List<Shell> gaps = new ArrayList<>();
        boolean shared = false;
        int count = 0;
        for (int i = 0; i + 1 < levels.size(); i++) {
            Level level = levels.get(i);
            Level next = levels.get(i + 1);
            count += level.room();
            if (!Radial.same(level, next)) {
                gaps.add(new Shell(count, level.energy(), next.energy()));
            } else {
                shared |= level.l() != next.l();
            }
        }
        if (shared) {
            return gaps;
        }
        List<Shell> wide = new ArrayList<>();
        for (int i = 0; i < gaps.size(); i++) {
            double sum = 0;
            for (int j = Math.max(0, i - 2); j <= Math.min(gaps.size() - 1, i + 2); j++) {
                sum += gaps.get(j).width();
            }
            // Past either end there is nothing, so a gap there needs less to stand out.
            if (gaps.get(i).width() > WIDE * sum / 5) {
                wide.add(gaps.get(i));
            }
        }
        return wide;
    }

    public double width() {
        return high - low;
    }
}
