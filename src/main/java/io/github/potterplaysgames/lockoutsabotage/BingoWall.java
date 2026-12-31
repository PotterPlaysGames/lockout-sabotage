package io.github.potterplaysgames.lockoutsabotage;

/**
 * Whether Bingo's options wall in the lobby shows its own page or makes room for ours.
 * The mixins cannot be given an object, so this is static. Everything happens on the server thread.
 */
public final class BingoWall {
    private static boolean covered;
    private static boolean empty;
    private static boolean ticked;
    private static boolean changedPage;

    private BingoWall() {
    }

    /** Bingo updates its wall. @return true if it should take its page away, because ours is there */
    public static boolean tick() {
        ticked = true;
        return covered;
    }

    /** Bingo's page is gone, so there is room for ours. */
    public static void emptied() {
        empty = true;
    }

    /** Bingo goes to another page, such as its warning when a match cannot start. That one goes first. */
    public static void changedPage() {
        changedPage = true;
    }

    /** @return whether there was a wall since the last time this was asked */
    static boolean wasTicked() {
        boolean was = ticked;
        ticked = false;
        return was;
    }

    static boolean hasChangedPage() {
        boolean has = changedPage;
        changedPage = false;
        return has;
    }

    static void cover(boolean newCovered) {
        covered = newCovered;
        empty = false;
    }

    static boolean isEmpty() {
        return empty;
    }
}
