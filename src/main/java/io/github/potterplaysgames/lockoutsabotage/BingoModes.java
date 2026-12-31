package io.github.potterplaysgames.lockoutsabotage;

/** Which of Bingo's modes are on. Inventory is not in here, because older versions send it another way. */
public record BingoModes(boolean lockout, boolean hiddenItems, boolean consumeItems) {
    /** What older versions were made for. */
    public static final BingoModes ONLY_LOCKOUT = new BingoModes(true, false, false);
}
