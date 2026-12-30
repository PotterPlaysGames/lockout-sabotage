package io.github.potterplaysgames.lockoutsabotage;

/**
 * Choices that are not simply a handicap for the other team. They travel through the pick queue as ids, like
 * handicaps do. Knows nothing about Minecraft, so it can be unit tested.
 */
public final class SpecialPicks {
    /** Usually hits the other team, sometimes twice, and sometimes hits whoever opened it. */
    public static final String MYSTERY_BOX = "special:mystery_box";
    private static final String CURE = "special:cure:";

    private static final String TEAM = "special:team:";

    private SpecialPicks() {
    }

    /** Takes this handicap away from the player's own team. */
    public static String cure(String handicap) {
        return CURE + handicap;
    }

    /** @return the handicap this choice cures, or null if it is not a cure */
    public static String curedBy(String option) {
        return option.startsWith(CURE) ? option.substring(CURE.length()) : null;
    }

    /** Aims at this team. The handicap is picked after it. */
    public static String team(String team) {
        return TEAM + team;
    }

    /** @return the team this choice aims at, or null if it is not a team */
    public static String teamIn(String option) {
        return option.startsWith(TEAM) ? option.substring(TEAM.length()) : null;
    }

    public static boolean isSpecial(String option) {
        return option.startsWith("special:");
    }
}
