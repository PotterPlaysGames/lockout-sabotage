package io.github.potterplaysgames.lockoutsabotage;

import java.util.UUID;

/**
 * One completed lockout goal.
 *
 * @param player     who completed it, or null if Bingo only credits the team
 * @param playerName the player's name for messages, or their id if they are offline
 * @param endedMatch true if the match was over by the time the goal was seen
 * @param stolenFrom the team that held it before, or null. Only happens in Inventory mode.
 * @param target     the team its sabotage hits, {@link Target#UNDECIDED}, or null for every other team
 */
public record GoalClaim(UUID player, String playerName, String goal, String team, boolean endedMatch,
                        String stolenFrom, String target) {
    public GoalClaim(UUID player, String playerName, String goal, String team, boolean endedMatch) {
        this(player, playerName, goal, team, endedMatch, null, null);
    }

    public GoalClaim withTarget(String newTarget) {
        return new GoalClaim(player, playerName, goal, team, endedMatch, stolenFrom, newTarget);
    }
}
