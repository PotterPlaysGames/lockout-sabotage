package io.github.potterplaysgames.lockoutsabotage;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Who a sabotage hits when there are more than two teams.
 * Knows nothing about Minecraft, so it can be unit tested.
 */
public enum Target {
    RANDOM_TEAM,
    LEADING_TEAM,
    ALL_TEAMS,
    /** The player picks a team before picking the handicap. */
    PLAYER_CHOICE;

    /** Stands in for a team until the player has picked one. */
    public static final String UNDECIDED = "?";

    /**
     * @param rivals the other teams, and how many goals each has
     * @return the team to hit, {@link #UNDECIDED} if the player has to say, or null for all of them
     */
    public String choose(Map<String, Integer> rivals, RandomGenerator random) {
        if (this == ALL_TEAMS || rivals.isEmpty()) {
            return null;
        }
        if (this == PLAYER_CHOICE) {
            return rivals.size() == 1 ? rivals.keySet().iterator().next() : UNDECIDED;
        }
        int most = rivals.values().stream().mapToInt(Integer::intValue).max().getAsInt();
        // A tie for the lead is settled at random
        List<String> candidates = rivals.keySet().stream()
                .filter(team -> this == RANDOM_TEAM || rivals.get(team) == most)
                .toList();
        return candidates.get(random.nextInt(candidates.size()));
    }
}
