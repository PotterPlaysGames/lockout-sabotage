package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavedMatchTest {
    @TempDir
    Path folder;

    @Test
    void remembersLinesAndUsedHandicaps() {
        Path file = folder.resolve("match.json");
        GoalTracker lines = new GoalTracker();
        Map<String, String> card = new HashMap<>();
        card.put("line0", null);
        lines.update(card, false);
        lines.update(Map.of("line0", "red"), false);
        SavedMatch saved = new SavedMatch();
        saved.lines = lines.save();
        saved.used = Set.of("blind");
        saved.save(file);

        SavedMatch loaded = SavedMatch.load(file);
        assertEquals(Set.of("blind"), loaded.used);
        assertEquals("red", loaded.lines.get("line0").holder);
    }

    @Test
    void readsFilesFromBeforeThoseExisted() throws IOException {
        Path file = folder.resolve("match.json");
        Files.writeString(file, "{\"earned\": {\"red\": 3}, \"cardSeen\": true}");
        SavedMatch loaded = SavedMatch.load(file);
        assertEquals(3, loaded.earned.get("red"));
        assertTrue(loaded.lines.isEmpty() && loaded.used.isEmpty());
    }
}
