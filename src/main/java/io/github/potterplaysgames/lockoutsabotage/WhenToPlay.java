package io.github.potterplaysgames.lockoutsabotage;

/** Which matches have sabotages. One setting, because the last two cannot be combined. */
public enum WhenToPlay {
    /** Also when nobody else is playing. Then players pick handicaps for themselves. */
    ALWAYS,
    WITH_OPPONENTS,
    NEVER
}
