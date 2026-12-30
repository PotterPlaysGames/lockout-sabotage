package io.github.potterplaysgames.lockoutsabotage;

import java.util.Locale;
import java.util.Set;

/** The small tasks that work off a handicap. Knows nothing about Minecraft, so it can be unit tested. */
public enum WorkTask {
    KILL(5, 1, Set.of("monster_phobia", "muscle_weakness", "arthritis", "blind")),
    MINE(64, 1, Set.of("broken_arm", "hand_tremors", "arthritis", "stage_fright")),
    /** Counted in centimeters, shown in blocks. */
    TRAVEL(400, 100, Set.of("amputated_leg", "paraplegia", "reduced_mobility", "hypotension", "sleep_apnea")),
    /** Some of these make jumping impossible, and others would do the task by themselves. */
    JUMP(60, 1, Set.of("paraplegia", "magnet_feet", "amputated_leg", "jump_curse")),
    /** Counted in ticks, shown in seconds. Everyone can do this one, so there is always a task to give. */
    SNEAK(45, 20, Set.of());

    public final String id = name().toLowerCase(Locale.ROOT);
    /** How much of it to do, in the unit that players see. */
    public final int goal;
    /** How many counted steps make up one of the unit that players see. */
    public final int steps;
    /** Handicaps that make this task too hard, or do it for you. */
    private final Set<String> badWith;

    WorkTask(int goal, int steps, Set<String> badWith) {
        this.goal = goal;
        this.steps = steps;
        this.badWith = badWith;
    }

    public boolean suits(Iterable<String> handicaps) {
        for (String handicap : handicaps) {
            if (badWith.contains(handicap)) {
                return false;
            }
        }
        return true;
    }
}
