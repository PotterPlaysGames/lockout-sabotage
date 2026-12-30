package io.github.potterplaysgames.lockoutsabotage;

import java.util.HashMap;
import java.util.Map;

/**
 * Decides which goals earn a sabotage: every few goals a team completes, up to a limit per match.
 * Knows nothing about Minecraft, so it can be unit tested.
 */
public final class PickPace {
    /** Returned by {@link #goalCompleted} when the team has used all its sabotages. */
    public static final int LIMIT_REACHED = -1;

    private int goalsPerPick;
    private int maxPicks;
    /** Goals each team has completed since its last sabotage. */
    private final Map<String, Integer> progress = new HashMap<>();
    private final Map<String, Integer> earned = new HashMap<>();

    /** @param maxPicks the most sabotages each team gets in a match, or 0 for no limit */
    public PickPace(int goalsPerPick, int maxPicks) {
        change(goalsPerPick, maxPicks);
    }

    /** Can be called in the middle of a match. Teams keep their progress and what they have used. */
    public void change(int goalsPerPick, int maxPicks) {
        this.goalsPerPick = goalsPerPick;
        this.maxPicks = maxPicks;
    }

    /** Forgets everything. Call this when a match starts. */
    public void reset() {
        progress.clear();
        earned.clear();
    }

    void saveTo(SavedMatch saved) {
        saved.progress = new HashMap<>(progress);
        saved.earned = new HashMap<>(earned);
    }

    void restoreFrom(SavedMatch saved) {
        reset();
        progress.putAll(saved.progress);
        earned.putAll(saved.earned);
    }

    /** For a sabotage that does not have to wait for more goals. @return false if the limit is reached */
    public boolean earnNow(String team) {
        if (maxPicks > 0 && earned.getOrDefault(team, 0) >= maxPicks) {
            return false;
        }
        earned.merge(team, 1, Integer::sum);
        return true;
    }

    /** @return 0 if this goal earns a sabotage, the number of goals still needed, or {@link #LIMIT_REACHED} */
    public int goalCompleted(String team) {
        if (maxPicks > 0 && earned.getOrDefault(team, 0) >= maxPicks) {
            return LIMIT_REACHED;
        }
        int completed = progress.merge(team, 1, Integer::sum);
        if (completed < goalsPerPick) {
            return goalsPerPick - completed;
        }
        progress.remove(team);
        earned.merge(team, 1, Integer::sum);
        return 0;
    }
}
