package io.github.potterplaysgames.lockoutsabotage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Works out which goals were newly completed by comparing the card with how it last looked.
 * Knows nothing about Minecraft, so it can be unit tested.
 *
 * <p>A goal only counts if it was seen unclaimed first. That skips free spaces and anything a
 * player already had when the match began. Each goal counts once per match, so losing and
 * reclaiming one does not count again. In Inventory mode it counts once for each team, because
 * another team can take a goal that was lost. Without Lockout only the first team to get it counts.
 */
public final class GoalTracker {
    /** @param stolenFrom the team that held it before, or null */
    public record Claim(String goal, String team, String stolenFrom) {
    }

    /** What is known about one goal. Saved with the match, so the names are part of the file. */
    public static final class Square {
        /** It was already claimed when first seen. */
        boolean ignored;
        /** The last team to have it, even if they lost it since. */
        String holder;
        /** Teams it has counted for. */
        Set<String> counted = new HashSet<>();
    }

    private final Map<String, Square> squares = new HashMap<>();

    /** Forgets everything. Call this when a match starts. */
    public void reset() {
        squares.clear();
    }

    /**
     * @param owners  every goal currently in play and the team holding it, or null if unclaimed
     * @param canLose whether teams can lose a goal, and others can take it
     * @return goals claimed since the last call
     */
    public List<Claim> update(Map<String, String> owners, boolean canLose) {
        List<Claim> claims = new ArrayList<>();
        owners.forEach((goal, owner) -> {
            Square square = squares.get(goal);
            if (square == null) {
                square = new Square();
                square.ignored = owner != null;
                squares.put(goal, square);
            }
            if (square.ignored || owner == null || owner.equals(square.holder)
                    || square.holder != null && !canLose) {
                return;
            }
            String before = square.holder;
            square.holder = owner;
            if (square.counted.add(owner)) {
                claims.add(new Claim(goal, owner, before));
            }
        });
        return claims;
    }

    /** Forgets goals that are no longer in play, so they count again if they come back. */
    public void keepOnly(Set<String> goals) {
        squares.keySet().retainAll(goals);
    }

    Map<String, Square> save() {
        return new HashMap<>(squares);
    }

    void restore(Map<String, Square> saved) {
        squares.clear();
        squares.putAll(saved);
    }
}
