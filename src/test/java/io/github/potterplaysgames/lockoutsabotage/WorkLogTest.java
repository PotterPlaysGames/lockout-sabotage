package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static io.github.potterplaysgames.lockoutsabotage.WorkDifficulty.EASY;
import static io.github.potterplaysgames.lockoutsabotage.WorkDifficulty.HARD;
import static io.github.potterplaysgames.lockoutsabotage.WorkDifficulty.MEDIUM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkLogTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final WorkLog log = new WorkLog(new Random(1));

    private static int allOf(WorkTask task) {
        return task.goal(EASY) * task.steps;
    }

    @Test
    void finishesOnlyThatPlayersHandicap() {
        log.add(alice, "mute", List.of("mute"), EASY);
        log.add(bob, "mute", List.of("mute"), EASY);
        WorkTask task = log.of(alice).getFirst().task();

        assertEquals(List.of(), log.progress(alice, task, allOf(task) - 1));
        assertEquals(List.of("mute"), log.progress(alice, task, 1));
        assertEquals(List.of(), log.of(alice));
        assertEquals(List.of(), log.progress(alice, task, allOf(task)));
        assertEquals(0, log.of(bob).getFirst().done());
    }

    @Test
    void showsProgressInTheUnitPlayersSee() {
        // The only task that suits all of these is sneaking
        List<String> held = List.of("paraplegia", "arthritis");
        log.add(alice, "arthritis", held, EASY);
        assertEquals(WorkTask.SNEAK, log.of(alice).getFirst().task());
        log.progress(alice, WorkTask.SNEAK, 59);
        assertEquals(2, log.of(alice).getFirst().done());
    }

    @Test
    void givesDifferentTasksWhileThereAreAny() {
        List<String> held = List.of("a", "b", "c", "d", "e");
        held.forEach(handicap -> log.add(alice, handicap, held, EASY));
        Set<WorkTask> tasks = log.of(alice).stream().map(WorkLog.Progress::task).collect(Collectors.toSet());
        assertEquals(Set.of(WorkTask.KILL, WorkTask.MINE, WorkTask.TRAVEL, WorkTask.JUMP, WorkTask.SNEAK), tasks);
    }

    @Test
    void replacesATaskThatANewHandicapMakesImpossible() {
        for (int seed = 0; seed < 50; seed++) {
            WorkLog log = new WorkLog(new Random(seed));
            log.add(alice, "mute", List.of("mute"), EASY);
            log.add(alice, "paraplegia", List.of("mute", "paraplegia"), EASY);
            assertEquals(2, log.of(alice).size());
            for (WorkLog.Progress job : log.of(alice)) {
                assertNotEquals(WorkTask.JUMP, job.task());
                assertNotEquals(WorkTask.TRAVEL, job.task());
            }
        }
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
        for (WorkTask task : WorkTask.values()) {
            assertTrue(task.goal(EASY) < task.goal(MEDIUM), task.id);
            assertTrue(task.goal(MEDIUM) < task.goal(HARD), task.id);
        }
        List<String> held = List.of("a", "b", "c", "d", "e", "f", "g");
        held.forEach(handicap -> log.add(alice, handicap, held, HARD));
        assertEquals(Set.of(WorkTask.values()),
                log.of(alice).stream().map(WorkLog.Progress::task).collect(Collectors.toSet()));
    }

    @Test
    void changingTheDifficultyKeepsTasksThatWereGiven() {
        // Both leave only sneaking and breeding
        List<String> held = List.of("paraplegia", "arthritis", "adhd");
        log.add(alice, "paraplegia", held, EASY);
        log.add(alice, "adhd", held, HARD);
        WorkLog.Progress first = log.of(alice).getFirst();
        assertEquals(WorkTask.SNEAK, first.task());
        assertEquals(WorkTask.SNEAK.goal(EASY), first.goal());
        assertEquals(WorkTask.BREED.goal(HARD), log.of(alice).getLast().goal());
    }
}
