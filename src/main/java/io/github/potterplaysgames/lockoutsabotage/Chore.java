package io.github.potterplaysgames.lockoutsabotage;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What works off each handicap, named after the handicap. {@link ChoreCounter} knows what counts towards them.
 * Free of Minecraft, for unit tests.
 */
public enum Chore {
    // How much on Easy, Medium and Hard. 0 means there is no way out, which is only for ones you can live with.
    // Then, if needed, how many counted steps are one of what players see (100 centimeters, 20 ticks), and
    // handicaps that make it impossible or do it for you.
    BLIND(10, 25, 50),
    MUTE(3, 8, 0),
    CANCER(1, 3, 5),
    AMPUTATED_OFFHAND(1, 2, 3),
    SHORT(10, 30, 60),
    ASTHMA(50, 150, 300, 100),
    NARCOLEPSY(4, 12, 24),
    POLLEN_ALLERGY(5, 15, 30),
    INSOMNIA(1, 2, 5),
    ARTHRITIS(4, 10, 20),
    BRITTLE_BONES(1, 3, 6, 1, "lactose_intolerance"),
    DEMENTIA(1, 2, 3),
    TOURETTES(45, 90, 150, 20),
    AMPUTATED_LEG(100, 300, 600, 100),
    KLEPTOMANIA(16, 32, 64),
    LACTOSE_INTOLERANCE(2, 6, 12),
    DIABETES(2, 5, 10, 1, "fish_allergy"),
    SEIZURES(1, 2, 4),
    OCD(1, 2, 4),
    CEREBRAL_PALSY(1, 3, 6),
    PARKINSONS(5, 15, 30),
    ADHD(1, 3, 6),
    VERTIGO(20, 60, 120, 100),
    SCHIZOPHRENIA(1, 4, 8),
    ANOSOGNOSIA(8, 24, 48),
    DEAF(8, 24, 48),
    SCOLIOSIS(1, 2, 0),
    COLOR_BLIND(4, 16, 0),
    DYSLEXIA(2, 6, 12),
    PARAPLEGIA(30, 80, 160, 100),
    REDUCED_MOBILITY(300, 800, 1500, 100, "amputated_leg"),
    CELIAC(3, 8, 16),
    TINNITUS(8, 24, 0),
    MUSCLE_WEAKNESS(16, 48, 96),
    RESPIRATORY_FAILURE(5, 15, 30),
    HYPOTENSION(60, 150, 300, 1, "paraplegia", "amputated_leg", "jump_curse"),
    POOR_CIRCULATION(200, 600, 1200, 1, "paraplegia", "amputated_leg", "asthma"),
    CLUMSINESS(3, 8, 16),
    FISH_ALLERGY(1, 3, 6, 1, "adhd", "narcolepsy"),
    CLAUSTROPHOBIA(32, 100, 200),
    SLOW_REFLEXES(2, 5, 10),
    MONSTER_PHOBIA(3, 10, 20),
    PARTIAL_DEAFNESS(1, 3, 0),
    INVERTED_VISION(50, 150, 300, 100, "brittle_bones"),
    HICCUPS(2, 5, 0),
    SNEEZING(6, 18, 36),
    JUMP_CURSE(4, 12, 24),
    MAGNET_FEET(5, 15, 30),
    SLEEPWALKING(1, 2, 4),
    STICKY_HAND(5, 15, 30),
    MYOPIA(16, 48, 96),
    HYPEROPIA(16, 48, 96),
    TUNNEL_VISION(64, 200, 400),
    PHANTOM_LIGHT(8, 24, 48),
    SPATIAL_DISORIENTATION(1, 2, 3),
    ARMOR_INTOLERANCE(1, 2, 4),
    DRUNK(2, 5, 10, 1, "celiac"),
    SLEEP_APNEA(32, 100, 200),
    HAND_TREMORS(10, 30, 60),
    VISUAL_AGNOSIA(1, 2, 3),
    MIGRAINE(1, 3, 6),
    BROKEN_ARM(3, 8, 16),
    PROSOPAGNOSIA(1, 3, 6),
    DEREALIZATION(16, 48, 96),
    FLATULENCE(5, 15, 0),
    STIFF_NECK(3, 8, 16),
    DOUBLE_VISION(3, 9, 18),
    MAIN_CHARACTER(20, 60, 120),
    SQUEAKY_SHOES(1, 3, 0),
    OVERSHARER(1, 2, 0),
    LIVE_COMMENTARY(5, 15, 0),
    PICKY_EATER(4, 10, 20),
    DELICIOUS(3, 8, 16),
    CHEAP_TOOLS(4, 12, 24),
    HOARDER(3, 8, 15),
    STAGE_FRIGHT(1, 4, 8),
    BAD_WARRANTY(2, 6, 12),
    MUSICAL_CHAIRS(8, 24, 48),
    VAMPIRE(4, 12, 24),
    /** For handicaps that are not in this list, and for when another handicap makes the real one impossible. */
    ANYTHING_ELSE(45, 90, 150, 20);

    private static final Map<String, Chore> BY_HANDICAP = Arrays.stream(values()).filter(chore -> chore != ANYTHING_ELSE)
            .collect(Collectors.toMap(chore -> chore.id, Function.identity()));

    public final String id = name().toLowerCase(Locale.ROOT);
    private final int[] goals;
    public final int steps;
    private final Set<String> badWith;

    Chore(int easy, int medium, int hard) {
        this(easy, medium, hard, 1);
    }

    Chore(int easy, int medium, int hard, int steps, String... badWith) {
        this.goals = new int[]{easy, medium, hard};
        this.steps = steps;
        this.badWith = Set.of(badWith);
    }

    /** @param held everything the player has now */
    public static Chore of(String handicap, Iterable<String> held) {
        Chore chore = BY_HANDICAP.getOrDefault(handicap, ANYTHING_ELSE);
        for (String other : held) {
            if (chore.badWith.contains(other)) {
                return ANYTHING_ELSE;
            }
        }
        return chore;
    }

    /** @return how much of it to do, in the unit that players see */
    public int goal(WorkDifficulty difficulty) {
        return goals[difficulty.ordinal()];
    }

    public static boolean isCurable(String handicap, WorkDifficulty difficulty) {
        return BY_HANDICAP.getOrDefault(handicap, ANYTHING_ELSE).goal(difficulty) > 0;
    }
}
