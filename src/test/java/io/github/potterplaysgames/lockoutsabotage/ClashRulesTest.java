package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClashRulesTest {
    private final ClashRules defaults = new ClashRules(new SabotageConfig().clashingHandicaps);

    @Test
    void keepsMovementHandicapsApart() {
        assertTrue(defaults.clashes(Set.of("paraplegia"), "reduced_mobility"));
        assertTrue(defaults.clashes(Set.of("mute", "amputated_leg"), "paraplegia"));
    }

    @Test
    void allowsDifferentKindsTogether() {
        assertFalse(defaults.clashes(Set.of("reduced_mobility", "mute"), "blind"));
        assertFalse(defaults.clashes(Set.of(), "blind"));
    }

    @Test
    void aHandicapCanBeInTwoGroups() {
        ClashRules rules = new ClashRules(List.of(List.of("a", "b"), List.of("b", "c")));
        assertTrue(rules.clashes(Set.of("a"), "b"));
        assertTrue(rules.clashes(Set.of("c"), "b"));
        assertFalse(rules.clashes(Set.of("a"), "c"));
    }

    @Test
    void doesNotClashWithItself() {
        assertFalse(defaults.clashes(Set.of("blind"), "blind"));
    }
}
