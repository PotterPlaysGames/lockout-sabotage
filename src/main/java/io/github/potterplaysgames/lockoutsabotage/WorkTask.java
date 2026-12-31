package io.github.potterplaysgames.lockoutsabotage;

import java.util.Locale;
import java.util.Set;

/** The tasks that work off a handicap. Knows nothing about Minecraft, so it can be unit tested. */
public enum WorkTask {
    KILL(5, 15, 30, 1, Set.of("monster_phobia", "muscle_weakness", "arthritis", "blind")),
    MINE(64, 200, 400, 1, Set.of("broken_arm", "hand_tremors", "arthritis", "stage_fright")),
    /** Counted in centimeters, shown in blocks. */
    TRAVEL(400, 1000, 2000, 100, Set.of("amputated_leg", "paraplegia", "reduced_mobility", "hypotension", "sleep_apnea")),
    /** Some of these make jumping impossible, and others would do the task by themselves. */
    JUMP(60, 150, 300, 1, Set.of("paraplegia", "magnet_feet", "amputated_leg", "jump_curse")),
    /** Counted in ticks, shown in seconds. Everyone can do this one, so there is always a task to give. */
    SNEAK(45, 90, 150, 20, Set.of()),
    BREED(0, 2, 5, 1, Set.of()),
    /** Changing slots reels the line in. */
    FISH(0, 3, 6, 1, Set.of("adhd", "blind", "narcolepsy"));

    public final String id = name().toLowerCase(Locale.ROOT);
    /** For each {@link WorkDifficulty}. 0 means that it is not used there. */
    private final int[] goals;
    /** How many counted steps make up one of the unit that players see. */
    public final int steps;
    /** Handicaps that make this task too hard, or do it for you. */
    private final Set<String> badWith;

    WorkTask(int easy, int medium, int hard, int steps, Set<String> badWith) {
        this.goals = new int[]{easy, medium, hard};
        this.steps = steps;
        this.badWith = badWith;
    }

    /** @return how much of it to do, in the unit that players see */
    public int goal(WorkDifficulty difficulty) {
        return goals[difficulty.ordinal()];
    }

    public boolean suits(Iterable<String> handicaps, WorkDifficulty difficulty) {
        if (goal(difficulty) == 0) {
            return false;
        }
        for (String handicap : handicaps) {
            if (badWith.contains(handicap)) {
                return false;
            }
        }
        return true;
    }
}
