package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TargetTest {
    private static final Map<String, Integer> RIVALS = Map.of("blue", 3, "green", 1, "yellow", 3);
    private final Random random = new Random(1);

    private Set<String> chosen(Target target, Map<String, Integer> rivals) {
        return IntStream.range(0, 100).mapToObj(i -> target.choose(rivals, random)).collect(Collectors.toSet());
    }

    @Test
    void randomCanHitAnyone() {
        assertEquals(RIVALS.keySet(), chosen(Target.RANDOM_TEAM, RIVALS));
    }

    @Test
    void leadingHitsTheMostGoalsAndSplitsTies() {
        assertEquals(Set.of("blue", "yellow"), chosen(Target.LEADING_TEAM, RIVALS));
        assertEquals(Set.of("blue"), chosen(Target.LEADING_TEAM, Map.of("blue", 200, "green", 199)));
    }

    @Test
    void allTeamsAndNobodyLeftHaveNoSingleTarget() {
        assertNull(Target.ALL_TEAMS.choose(RIVALS, random));
        assertNull(Target.RANDOM_TEAM.choose(Map.of(), random));
        assertNull(Target.LEADING_TEAM.choose(Map.of(), random));
    }

    @Test
    void playerIsOnlyAskedWhenThereIsAChoice() {
        assertEquals(Target.UNDECIDED, Target.PLAYER_CHOICE.choose(RIVALS, random));
        assertEquals("blue", Target.PLAYER_CHOICE.choose(Map.of("blue", 0), random));
        assertNull(Target.PLAYER_CHOICE.choose(Map.of(), random));
    }

    @Test
    void newConfigsHitARandomTeam() {
        assertEquals(Target.RANDOM_TEAM, new SabotageConfig().target);
    }
}
