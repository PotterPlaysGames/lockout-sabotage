package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SabotageConfigTest {
    @TempDir
    Path folder;

    @Test
    void addsNewSettingsToAnOlderFileAndKeepsTheRest() throws IOException {
        Path file = folder.resolve("lockoutsabotage.json");
        Files.writeString(file, "{\"secondsToChoose\": 20, \"choices\": 2, \"excludedHandicaps\": [\"blind\"]}");

        SabotageConfig config = SabotageConfig.load(file);

        assertEquals(20, config.secondsToChoose);
        assertEquals(2, config.goalsPerSabotage);
        assertEquals(4, config.maxSabotagesPerTeam);
        String saved = Files.readString(file);
        assertTrue(saved.contains("\"goalsPerSabotage\": 2") && saved.contains("\"secondsToChoose\": 20")
                && saved.contains("blind"), saved);
    }

    @Test
    void excludesParaplegiaInOlderFilesOnlyOnce() throws IOException {
        Path file = folder.resolve("lockoutsabotage.json");
        Files.writeString(file, "{\"excludedHandicaps\": [\"blind\"]}");
        assertEquals(List.of("blind", "paraplegia"), SabotageConfig.load(file).excludedHandicaps);

        // Someone who takes it back out should not have it added again
        Files.writeString(file, Files.readString(file).replaceAll(",\\s*\"paraplegia\"\\s*\\]", "]"));
        assertEquals(List.of("blind"), SabotageConfig.load(file).excludedHandicaps);
    }

    @Test
    void leavesABrokenFileAlone() throws IOException {
        Path file = folder.resolve("lockoutsabotage.json");
        Files.writeString(file, "{ oops");

        assertEquals(2, SabotageConfig.load(file).goalsPerSabotage);
        assertEquals("{ oops", Files.readString(file));
    }

    @Test
    void savesChangesAndResetsThem() {
        Path file = folder.resolve("lockoutsabotage.json");
        SabotageConfig config = SabotageConfig.load(file);
        assertTrue(Setting.MAX_SABOTAGES.set(config, 0));
        assertTrue(Setting.AVOID_CLASHES.set(config, 0));
        config.setOffered("dyslexia", true);
        config.setOffered("blind", false);
        config.save();

        SabotageConfig loaded = SabotageConfig.load(file);
        assertEquals(0, loaded.maxSabotagesPerTeam);
        assertFalse(loaded.avoidClashes);
        assertEquals(List.of("inverted_vision", "stiff_neck", "paraplegia", "blind"), loaded.excludedHandicaps);

        loaded.resetToDefaults();
        assertEquals(4, loaded.maxSabotagesPerTeam);
        assertTrue(loaded.avoidClashes);
        assertEquals(new SabotageConfig().excludedHandicaps, loaded.excludedHandicaps);
    }

    @Test
    void refusesValuesOutOfRange() {
        SabotageConfig config = new SabotageConfig();
        assertFalse(Setting.GOALS_PER_SABOTAGE.set(config, 0));
        assertFalse(Setting.CHOICES.set(config, 4));
        assertEquals(2, config.goalsPerSabotage);
        assertEquals(3, config.choices);
    }

    @Test
    void savingKeepsACopyOfABrokenFile() throws IOException {
        Path file = folder.resolve("lockoutsabotage.json");
        Files.writeString(file, "{ oops");
        SabotageConfig config = SabotageConfig.load(file);
        config.save();
        assertEquals("{ oops", Files.readString(folder.resolve("lockoutsabotage.json.broken")));
        assertEquals(2, SabotageConfig.load(file).goalsPerSabotage);
    }

    @Test
    void keepsTheCureSettingFromOlderFiles() throws IOException {
        Path file = folder.resolve("lockoutsabotage.json");
        Files.writeString(file, "{\"cure\": false}");
        assertEquals(Escape.NONE, SabotageConfig.load(file).escape);
        assertFalse(Files.readString(file).contains("\"cure\""));
        assertEquals(Escape.NONE, SabotageConfig.load(file).escape);

        Files.writeString(file, "{\"cure\": true}");
        assertEquals(Escape.CURE, SabotageConfig.load(file).escape);
    }

    @Test
    void knowsWhichSettingsDoNothing() {
        Setting.Situation all = new Setting.Situation(3, 50, true, true,
                new BingoModes(true, true, true, false), true, true, true);
        Setting.Situation none = new Setting.Situation(1, 0, false, false,
                new BingoModes(true, false, false, false), false, false, false);
        Setting.Situation noLockout = new Setting.Situation(3, 50, true, true,
                new BingoModes(false, false, false, false), true, false, true);
        for (Setting setting : List.of(Setting.MYSTERY_BOX, Setting.AVOID_CLASHES, Setting.VAMPIRE_KILLS,
                Setting.STEALING, Setting.HIDDEN_SQUARE_RETURNS, Setting.WORK_DIFFICULTY,
                Setting.SECRET_HANDICAPS, Setting.SINGLE_USE)) {
            assertTrue(setting.isUseful(all), setting.id);
            assertFalse(setting.isUseful(none), setting.id);
        }
        assertTrue(Setting.CHOICES.isUseful(none));
        // Needs both
        assertFalse(Setting.HIDDEN_SQUARE_RETURNS.isUseful(new Setting.Situation(3, 0, true, true,
                new BingoModes(true, true, true, false), true, true, true)));
        // Lines are for playing without Lockout, and stealing is for playing with it
        assertTrue(Setting.LINE_BONUS.isUseful(noLockout));
        assertFalse(Setting.STEALING.isUseful(noLockout));
        assertFalse(Setting.LINE_BONUS.isUseful(all));
        // Alone they do something else, whether Lockout is on or not
        for (boolean lockout : new boolean[]{true, false}) {
            Setting.Situation alone = new Setting.Situation(3, 50, true, true,
                    new BingoModes(lockout, false, false, true), true, false, false);
            assertTrue(Setting.LINE_BONUS.isUseful(alone));
            assertTrue(Setting.STEALING.isUseful(alone));
        }
    }

    @Test
    void addsNewClashesToOlderFilesOnlyOnce() throws IOException {
        Path file = folder.resolve("lockoutsabotage.json");
        Files.writeString(file, "{\"version\": 1, \"clashingHandicaps\": [[\"reduced_mobility\", \"asthma\"]]}");
        List<List<String>> expected = List.of(List.of("reduced_mobility", "asthma", "hoarder"),
                List.of("vampire", "armor_intolerance"), List.of("hoarder", "kleptomania"),
                List.of("picky_eater", "diabetes"));
        assertEquals(expected, SabotageConfig.load(file).clashingHandicaps);
        assertEquals(expected, SabotageConfig.load(file).clashingHandicaps);
    }

    /** Gson reads a comma after the last entry as one more entry that is null. */
    @Test
    void survivesTrailingCommas() throws IOException {
        Path file = folder.resolve("commas.json");
        Files.writeString(file, """
                {
                  "excludedHandicaps": ["blind", ],
                  "clashingHandicaps": [["hoarder", "vampire", ], ],
                  "version": 1
                }""");
        SabotageConfig config = SabotageConfig.load(file);
        assertEquals(List.of("blind"), config.excludedHandicaps);
        assertTrue(config.clashingHandicaps.contains(List.of("hoarder", "vampire")));
        assertTrue(config.clashingHandicaps.stream().allMatch(group ->
                group != null && group.stream().noneMatch(Objects::isNull)));
    }

    @Test
    void stepsThroughValues() {
        assertEquals(3, Setting.GOALS_PER_SABOTAGE.step(2, true));
        assertEquals(1, Setting.GOALS_PER_SABOTAGE.step(1, false));
        // No limit comes after the highest number
        assertEquals(0, Setting.MAX_SABOTAGES.step(12, true));
        assertEquals(0, Setting.MAX_SABOTAGES.step(0, true));
        assertEquals(12, Setting.MAX_SABOTAGES.step(0, false));
        assertEquals(1, Setting.MAX_SABOTAGES.step(1, false));
        assertEquals(60, Setting.HIDDEN_SQUARE_CHANCE.step(50, true));
        assertEquals(50, Setting.HIDDEN_SQUARE_CHANCE.step(55, false));
        assertEquals(60, Setting.HIDDEN_SQUARE_CHANCE.step(55, true));
        assertEquals(0, Setting.HIDDEN_SQUARE_CHANCE.step(0, false));
        assertEquals(100, Setting.HIDDEN_SQUARE_CHANCE.step(100, true));
        assertEquals(0, Setting.ESCAPE.step(Setting.ESCAPE.max, true));
        assertEquals(0, Setting.MYSTERY_BOX.step(1, true));
    }
}
