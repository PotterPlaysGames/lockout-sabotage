package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PickPaceTest {
    private static List<Integer> goals(PickPace pace, String team, int count) {
        return IntStream.range(0, count).mapToObj(i -> pace.goalCompleted(team)).toList();
    }

    @Test
    void everySecondGoalEarnsAPickUntilTheLimit() {
        assertEquals(List.of(1, 0, 1, 0, 1, 0, 1, 0, -1, -1, -1), goals(new PickPace(2, 4), "red", 11));
    }

    @Test
    void countsDownWhenPicksAreFurtherApart() {
        assertEquals(List.of(2, 1, 0, 2, 1, 0, -1), goals(new PickPace(3, 2), "red", 7));
    }

    @Test
    void everyGoalCanEarnAPick() {
        assertEquals(List.of(0, 0, -1), goals(new PickPace(1, 2), "red", 3));
    }

    @Test
    void zeroMeansNoLimit() {
        assertEquals(50, goals(new PickPace(2, 0), "red", 100).stream().filter(left -> left == 0).count());
    }

    @Test
    void teamsAreCountedSeparately() {
        PickPace pace = new PickPace(2, 1);
        assertEquals(List.of(1, 0, -1), goals(pace, "red", 3));
        assertEquals(List.of(1, 0, -1), goals(pace, "blue", 3));
    }

    @Test
    void resetStartsOver() {
        PickPace pace = new PickPace(2, 1);
        goals(pace, "red", 5);
        pace.reset();
        assertEquals(List.of(1, 0), goals(pace, "red", 2));
    }

    @Test
    void settingsCanChangeInTheMiddleOfAMatch() {
        PickPace pace = new PickPace(3, 1);
        assertEquals(List.of(2, 1), goals(pace, "red", 2));
        pace.change(2, 1);
        // Already had enough goals under the new setting, so the next one earns it
        assertEquals(List.of(0, -1), goals(pace, "red", 2));
        pace.change(2, 2);
        assertEquals(List.of(1, 0, -1), goals(pace, "red", 3));
    }

    @Test
    void keepsCountingAfterARestart(@TempDir Path folder) {
        Path file = folder.resolve("saved.json");
        PickPace before = new PickPace(2, 2);
        assertEquals(List.of(1, 0, 1), goals(before, "red", 3));
        SavedMatch saved = SavedMatch.load(file);
        before.saveTo(saved);
        saved.save(file);

        PickPace after = new PickPace(2, 2);
        after.restoreFrom(SavedMatch.load(file));
        assertEquals(List.of(0, -1), goals(after, "red", 2));
    }

    @Test
    void startsOverIfTheSavedMatchCannotBeRead(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("saved.json");
        Files.writeString(file, "{\"earned\": {\"red\": ");
        assertEquals(new HashMap<>(), SavedMatch.load(file).earned);
    }

    @Test
    void stealingUsesTheLimitButNotTheProgress() {
        PickPace pace = new PickPace(2, 2);
        assertEquals(List.of(1), goals(pace, "red", 1));
        assertTrue(pace.earnNow("red"));
        assertEquals(List.of(0), goals(pace, "red", 1));
        assertFalse(pace.earnNow("red"));
    }
}
