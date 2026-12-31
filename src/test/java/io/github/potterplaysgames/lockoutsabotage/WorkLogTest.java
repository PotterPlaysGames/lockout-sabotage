package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static io.github.potterplaysgames.lockoutsabotage.WorkDifficulty.EASY;
import static io.github.potterplaysgames.lockoutsabotage.WorkDifficulty.HARD;
import static io.github.potterplaysgames.lockoutsabotage.WorkDifficulty.MEDIUM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkLogTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final WorkLog log = new WorkLog();

    private WorkLog.Progress first() {
        return log.of(alice).getFirst();
    }

    @Test
    void finishesOnlyThatPlayersHandicap() {
        log.add(alice, "blind", List.of("blind"), EASY);
        log.add(bob, "blind", List.of("blind"), EASY);
        assertEquals(Chore.BLIND, first().chore());

        assertEquals(List.of(), log.progress(alice, Chore.MUTE, 1000));
        assertEquals(List.of(), log.progress(alice, Chore.BLIND, Chore.BLIND.goal(EASY) - 1));
        assertEquals(List.of("blind"), log.progress(alice, Chore.BLIND, 1));
        assertEquals(List.of(), log.of(alice));
        assertEquals(List.of(), log.progress(alice, Chore.BLIND, 1000));
        assertEquals(0, log.of(bob).getFirst().done());
    }

    @Test
    void showsProgressInTheUnitPlayersSee() {
        log.add(alice, "tourettes", List.of("tourettes"), EASY);
        log.progress(alice, Chore.TOURETTES, 59);
        assertEquals(2, first().done());
    }

    @Test
    void replacesAChoreThatAnotherHandicapMakesImpossible() {
        log.add(alice, "drunk", List.of("drunk"), MEDIUM);
        log.progress(alice, Chore.DRUNK, 3);
        log.add(alice, "celiac", List.of("drunk", "celiac"), MEDIUM);
        assertEquals(new WorkLog.Progress("drunk", Chore.ANYTHING_ELSE, WorkLog.State.DOING, 0, 90, -1), first());
        assertEquals(Chore.CELIAC, log.of(alice).getLast().chore());
        // The other way around
        log.add(bob, "celiac", List.of("celiac"), MEDIUM);
        log.add(bob, "drunk", List.of("celiac", "drunk"), MEDIUM);
        assertEquals(Chore.ANYTHING_ELSE, log.of(bob).getLast().chore());
        // Another one after that does not undo the new chore
        log.progress(alice, Chore.ANYTHING_ELSE, 40);
        log.add(alice, "mute", List.of("drunk", "celiac", "mute"), MEDIUM);
        assertEquals(2, first().done());
    }

    @Test
    void hasAChoreForUnknownHandicaps() {
        log.add(alice, "from_a_newer_version", List.of("from_a_newer_version"), HARD);
        assertEquals(Chore.ANYTHING_ELSE, first().chore());
        assertEquals(WorkLog.State.DOING, first().state());
    }

    @Test
    void hardRunsOutOfTime() {
        log.add(alice, "blind", List.of("blind"), HARD);
        assertEquals(List.of(), log.passTime(alice, WorkLog.HARD_TICKS - 1));
        assertEquals(1, first().ticksLeft());
        assertEquals(List.of("blind"), log.passTime(alice, 10));
        assertEquals(WorkLog.State.TOO_LATE, first().state());
        assertEquals(List.of(), log.passTime(alice, 10));
        assertEquals(List.of(), log.progress(alice, Chore.BLIND, 1000));

        log.add(bob, "blind", List.of("blind"), MEDIUM);
        assertEquals(List.of(), log.passTime(bob, 100 * WorkLog.HARD_TICKS));
        assertEquals(WorkLog.State.DOING, log.of(bob).getFirst().state());
    }

    @Test
    void onlyHardHasHandicapsWithNoWayOut() {
        log.add(alice, "mute", List.of("mute"), HARD);
        assertEquals(WorkLog.State.INCURABLE, first().state());
        assertEquals(List.of(), log.progress(alice, Chore.MUTE, 1000));
        assertEquals(List.of(), log.passTime(alice, WorkLog.HARD_TICKS));
        log.add(bob, "mute", List.of("mute"), MEDIUM);
        assertEquals(WorkLog.State.DOING, log.of(bob).getFirst().state());
    }

    @Test
    void forgetsHandicapsThatWentAway() {
        log.add(alice, "mute", List.of("mute"), EASY);
        log.add(alice, "deaf", List.of("mute", "deaf"), EASY);
        log.keepOnly(alice, List.of("deaf"));
        assertEquals(List.of("deaf"), log.of(alice).stream().map(WorkLog.Progress::handicap).toList());
        // With stacking off, the new one replaced the old one
        log.add(alice, "short", List.of("short"), EASY);
        assertEquals(List.of("short"), log.of(alice).stream().map(WorkLog.Progress::handicap).toList());
        log.keepOnly(alice, List.of());
        assertTrue(log.isEmpty());
    }

    @Test
    void harderMeansMoreToDo() {
        for (Chore chore : Chore.values()) {
            assertTrue(chore.goal(EASY) > 0, chore.id);
            assertTrue(chore.goal(EASY) < chore.goal(MEDIUM), chore.id);
            assertTrue(chore.goal(HARD) == 0 || chore.goal(MEDIUM) < chore.goal(HARD), chore.id);
        }
    }

    @Test
    void everyChoreFitsItsOwnHandicapAndHasText() throws IOException {
        try (InputStream file = Chore.class.getResourceAsStream("/assets/lockoutsabotage/lang/en_us.json")) {
            assertNotNull(file);
            String text = new String(file.readAllBytes(), StandardCharsets.UTF_8);
            for (Chore chore : Chore.values()) {
                assertEquals(chore, Chore.of(chore.id, List.of(chore.id)), chore.id);
                assertTrue(text.contains("\"lockoutsabotage.work." + chore.id + "\""), chore.id);
            }
        }
    }

    @Test
    void changingTheDifficultyKeepsChoresThatWereGiven() {
        log.add(alice, "blind", List.of("blind"), EASY);
        log.add(alice, "deaf", List.of("blind", "deaf"), HARD);
        assertEquals(Chore.BLIND.goal(EASY), first().goal());
        assertEquals(Chore.DEAF.goal(HARD), log.of(alice).getLast().goal());
    }
}
