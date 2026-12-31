package io.github.potterplaysgames.lockoutsabotage;

/**
 * What kind of match it is. Inventory is not in here, because older versions send it another way.
 *
 * @param alone whether there is only one player or team, so players pick handicaps for themselves
 */
public record BingoModes(boolean lockout, boolean hiddenItems, boolean consumeItems, boolean alone) {
    /** What older versions were made for. */
    public static final BingoModes ONLY_LOCKOUT = new BingoModes(true, false, false, false);
}
