package io.github.potterplaysgames.lockoutsabotage;

/** How players can get rid of a handicap before the match ends. One setting, so they cannot be combined. */
public enum Escape {
    NONE,
    /** Spend a pick to take one off the whole team. */
    CURE,
    /** Each player does a small task to lose their own. */
    WORK_IT_OFF
}
