package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GoalTrackerTest {
    private final GoalTracker tracker = new GoalTracker();

    /** Takes goal, owner, goal, owner... because Map.of does not allow null owners. */
    private static Map<String, String> card(String... goalsAndOwners) {
        Map<String, String> card = new HashMap<>();
        for (int i = 0; i < goalsAndOwners.length; i += 2) {
            card.put(goalsAndOwners[i], goalsAndOwners[i + 1]);
        }
        return card;
    }

    /** The team that completed each goal, in a normal match. */
    private Map<String, String> update(Map<String, String> card) {
        return tracker.update(card, false).stream()
                .collect(Collectors.toMap(GoalTracker.Claim::goal, GoalTracker.Claim::team));
    }

    private List<GoalTracker.Claim> inventory(String owner) {
        return tracker.update(card("egg", owner), true);
    }

    @Test
    void reportsANewClaimOnce() {
        assertEquals(Map.of(), update(card("egg", null, "bed", null)));
        assertEquals(Map.of("egg", "red"), update(card("egg", "red", "bed", null)));
        assertEquals(Map.of(), update(card("egg", "red", "bed", null)));
    }

    @Test
    void reportsTwoClaimsInOneTick() {
        update(card("egg", null, "bed", null));
        assertEquals(Map.of("egg", "red", "bed", "blue"), update(card("egg", "red", "bed", "blue")));
    }

    @Test
    void ignoresGoalsAlreadyClaimedWhenFirstSeen() {
        assertEquals(Map.of(), update(card("free", "red")));
    }

    @Test
    void reclaimingALostGoalDoesNotCountAgain() {
        update(card("egg", null));
        update(card("egg", "red"));
        assertEquals(Map.of(), update(card("egg", null)));
        assertEquals(Map.of(), update(card("egg", "blue")));
    }

    @Test
    void resetStartsAFreshMatch() {
        update(card("egg", null));
        update(card("egg", "red"));
        tracker.reset();
        update(card("egg", null));
        assertEquals(Map.of("egg", "blue"), update(card("egg", "blue")));
    }

    @Test
    void inInventoryModeAnotherTeamCanStealALostGoal() {
        inventory(null);
        assertEquals(List.of(new GoalTracker.Claim("egg", "red", null)), inventory("red"));
        assertEquals(List.of(), inventory(null));
        assertEquals(List.of(), inventory("red")); // picked it up again
        assertEquals(List.of(), inventory(null));
        assertEquals(List.of(new GoalTracker.Claim("egg", "blue", "red")), inventory("blue"));
        // Going back and forth does not keep counting
        assertEquals(List.of(), inventory("red"));
        assertEquals(List.of(), inventory("blue"));
        assertEquals(List.of(new GoalTracker.Claim("egg", "green", "blue")), inventory("green"));
    }

    @Test
    void withoutLockoutOnlyTheFirstTeamCounts() {
        update(card("egg", null));
        assertEquals(Map.of("egg", "red"), update(card("egg", "red")));
        // Both have it now, and which one is passed on is up to chance
        assertEquals(Map.of(), update(card("egg", "blue")));
        assertEquals(Map.of(), update(card("egg", "red")));
    }

    @Test
    void stealingIsRememberedOverARestart() {
        inventory(null);
        inventory("red");
        Map<String, GoalTracker.Square> saved = tracker.save();
        tracker.reset();
        tracker.restore(saved);
        assertEquals(List.of(), inventory("red"));
        assertEquals(List.of(new GoalTracker.Claim("egg", "blue", "red")), inventory("blue"));
    }

    @Test
    void aReplacedGoalCountsAgainWhenItComesBack() {
        update(card("egg", null));
        assertEquals(Map.of("egg", "red"), update(card("egg", "red")));
        tracker.keepOnly(Set.of("bed"));
        update(card("egg", null));
        assertEquals(Map.of("egg", "red"), update(card("egg", "red")));
    }
}
