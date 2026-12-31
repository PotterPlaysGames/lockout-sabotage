package io.github.potterplaysgames.lockoutsabotage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Server settings, read once at startup from config/lockoutsabotage.json. */
public final class SabotageConfig {
    /** One key per choice, so there cannot be more choices than keys. */
    public static final int MAX_CHOICES = 3;
    private static final int VERSION = 2;
    private static final int MAX_SECONDS = 60 * 60;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Which matches have sabotages. */
    public WhenToPlay sabotages = WhenToPlay.ALWAYS;
    /** Counts the whole team's goals. */
    public int goalsPerSabotage = 2;
    /** The most sabotages each team can send in a match. 0 means no limit. */
    public int maxSabotagesPerTeam = 4;
    public int secondsToChoose = 15;
    public int choices = 3;
    /** Who a sabotage hits when there are more than two teams. */
    public Target target = Target.RANDOM_TEAM;
    /** Whether clashingHandicaps is used. */
    public boolean avoidClashes = true;
    /** Whether the last choice is a mystery box. */
    public boolean mysteryBox = true;
    /** How players can get rid of a handicap early. */
    public Escape escape = Escape.CURE;
    /** Only used with {@link Escape#WORK_IT_OFF}. */
    public WorkDifficulty workDifficulty = WorkDifficulty.MEDIUM;
    /** How likely it is that a match has a hidden square that gives a bonus sabotage, in percent. 0 means never. */
    public int hiddenSquareChance = 50;
    /**
     * Inventory mode only: whether taking a goal from another team gives a sabotage against them straight away.
     * When alone, whether losing a goal gives you a handicap.
     */
    public boolean stealing = true;
    /** Replace Goals only: whether another square can be hidden once the last one was found. */
    public boolean hiddenSquareReturns = true;
    /**
     * Without Lockout only: whether the first team to finish a line gets a bonus sabotage.
     * When alone, whether a line cures one handicap, in any mode.
     */
    public boolean lineBonus = true;
    /** Hidden Items mode only: whether a team is not told which handicap it got. */
    public boolean secretHandicaps = true;
    /** Consume Items mode only: whether each handicap can only be sent once in a match. */
    public boolean singleUse = true;
    /** Whether sunlight can kill someone with the Vampire handicap. If not, it stops at 2 hearts. */
    public boolean vampireKills;
    public List<String> excludedHandicaps = List.of("inverted_vision", "stiff_neck", "dyslexia", "paraplegia");
    /** Nobody is given two handicaps from the same group at once. */
    public List<List<String>> clashingHandicaps = List.of(
            // Moving
            List.of("paraplegia", "amputated_leg", "reduced_mobility", "asthma", "hypotension", "poor_circulation",
                    "claustrophobia", "slow_reflexes", "monster_phobia", "sneezing", "sleep_apnea", "magnet_feet",
                    "drunk", "narcolepsy", "sleepwalking", "jump_curse", "spatial_disorientation", "hoarder"),
            // Seeing
            List.of("blind", "color_blind", "myopia", "hyperopia", "tunnel_vision", "phantom_light",
                    "visual_agnosia", "migraine", "derealization", "double_vision", "inverted_vision", "scoliosis",
                    "vertigo"),
            // Mining and fighting
            List.of("arthritis", "broken_arm", "hand_tremors", "muscle_weakness", "stage_fright"),
            // Aiming
            List.of("parkinsons", "tourettes", "cerebral_palsy", "seizures", "hiccups", "sneezing", "stiff_neck",
                    "vertigo", "spatial_disorientation"),
            // Hotbar and items
            List.of("adhd", "sticky_hand", "dementia", "clumsiness"),
            // No way around one because of the other
            List.of("vampire", "armor_intolerance"),
            List.of("hoarder", "kleptomania"),
            List.of("picky_eater", "diabetes"));
    /** From 0.4.0, before it became part of escape. Null, and so not written, once it has been read. */
    private Boolean cure;
    /** Which defaults the file was written with. Files from before 0.3.0 do not have it, so they read as 0. */
    private int version;
    // Gson leaves out transient fields, so these are not written to the file
    private transient Path file;
    private transient boolean unreadable;

    public static SabotageConfig load(Path file) {
        SabotageConfig config = new SabotageConfig();
        try {
            if (Files.exists(file)) {
                SabotageConfig loaded = GSON.fromJson(Files.readString(file), SabotageConfig.class);
                if (loaded != null) {
                    config = loaded;
                    config.dropEmptyEntries();
                    config.addNewDefaults();
                }
            } else {
                Files.createDirectories(file.toAbsolutePath().getParent());
            }
            // Also adds settings that are new since the file was written
            config.write(file);
        } catch (IOException | JsonParseException e) {
            // Leaves the broken file alone so it can be fixed by hand
            LockoutSabotage.LOGGER.error("Could not read {}, using default settings", file, e);
            config.unreadable = true;
        }
        config.file = file;
        config.fixInvalidValues();
        return config;
    }

    /** Writes the settings to the file they came from. */
    public void save() {
        try {
            if (unreadable) {
                // Keep a copy of the file that could not be read, in case someone wants to fix it
                if (Files.exists(file)) {
                    Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"),
                            StandardCopyOption.REPLACE_EXISTING);
                }
                unreadable = false;
            }
            write(file);
        } catch (IOException e) {
            LockoutSabotage.LOGGER.error("Could not save {}", file, e);
        }
    }

    private void write(Path to) throws IOException {
        version = VERSION;
        Files.writeString(to, GSON.toJson(this));
    }

    public void setOffered(String handicap, boolean offered) {
        List<String> excluded = new ArrayList<>(excludedHandicaps);
        excluded.removeIf(handicap::equals);
        if (!offered) {
            excluded.add(handicap);
        }
        excludedHandicaps = excluded;
    }

    /** Puts back everything the settings screen can change. */
    public void resetToDefaults() {
        SabotageConfig defaults = new SabotageConfig();
        for (Setting setting : Setting.values()) {
            setting.set(this, setting.get(defaults));
        }
        excludedHandicaps = defaults.excludedHandicaps;
    }

    /** New settings are added by themselves. This is for new entries in a list the file already has. */
    private void addNewDefaults() {
        if (cure != null) {
            escape = cure ? Escape.CURE : Escape.NONE;
            cure = null;
        }
        if (version < 1 && excludedHandicaps != null && !excludedHandicaps.contains("paraplegia")) {
            excludedHandicaps = new ArrayList<>(excludedHandicaps);
            excludedHandicaps.add("paraplegia");
        }
        if (version < 2 && clashingHandicaps != null) {
            // Next to handicaps they are like, in case someone changed the groups
            List<List<String>> groups = new ArrayList<>();
            for (List<String> group : clashingHandicaps) {
                List<String> added = new ArrayList<>(group);
                if (group.contains("reduced_mobility")) {
                    added.add("hoarder");
                }
                if (group.contains("arthritis")) {
                    added.add("stage_fright");
                }
                groups.add(added);
            }
            groups.add(List.of("vampire", "armor_intolerance"));
            groups.add(List.of("hoarder", "kleptomania"));
            groups.add(List.of("picky_eater", "diabetes"));
            clashingHandicaps = groups;
        }
    }

    /** A comma after the last entry of a list is an easy mistake, and is read as one more entry that is null. */
    private void dropEmptyEntries() {
        if (excludedHandicaps != null) {
            excludedHandicaps = excludedHandicaps.stream().filter(Objects::nonNull).toList();
        }
        if (clashingHandicaps != null) {
            clashingHandicaps = clashingHandicaps.stream().filter(Objects::nonNull)
                    .map(group -> group.stream().filter(Objects::nonNull).toList()).toList();
        }
    }

    private void fixInvalidValues() {
        if (goalsPerSabotage < 1) {
            LockoutSabotage.LOGGER.warn("goalsPerSabotage must be at least 1, using 2");
            goalsPerSabotage = 2;
        }
        if (maxSabotagesPerTeam < 0) {
            LockoutSabotage.LOGGER.warn("maxSabotagesPerTeam must be 0 (no limit) or more, using 4");
            maxSabotagesPerTeam = 4;
        }
        if (secondsToChoose < 1 || secondsToChoose > MAX_SECONDS) {
            LockoutSabotage.LOGGER.warn("secondsToChoose must be 1 to {}, using 15", MAX_SECONDS);
            secondsToChoose = 15;
        }
        if (choices < 1 || choices > MAX_CHOICES) {
            LockoutSabotage.LOGGER.warn("choices must be 1 to {}, using {}", MAX_CHOICES, MAX_CHOICES);
            choices = MAX_CHOICES;
        }
        if (sabotages == null) {
            LockoutSabotage.LOGGER.warn("sabotages must be ALWAYS, WITH_OPPONENTS or NEVER, using ALWAYS");
            sabotages = WhenToPlay.ALWAYS;
        }
        if (target == null) {
            LockoutSabotage.LOGGER.warn("target must be RANDOM_TEAM, LEADING_TEAM, ALL_TEAMS or PLAYER_CHOICE, using RANDOM_TEAM");
            target = Target.RANDOM_TEAM;
        }
        if (escape == null) {
            LockoutSabotage.LOGGER.warn("escape must be NONE, CURE or WORK_IT_OFF, using CURE");
            escape = Escape.CURE;
        }
        if (workDifficulty == null) {
            LockoutSabotage.LOGGER.warn("workDifficulty must be EASY, MEDIUM or HARD, using MEDIUM");
            workDifficulty = WorkDifficulty.MEDIUM;
        }
        if (hiddenSquareChance < 0 || hiddenSquareChance > 100) {
            LockoutSabotage.LOGGER.warn("hiddenSquareChance must be 0 to 100, using 50");
            hiddenSquareChance = 50;
        }
        if (excludedHandicaps == null) {
            excludedHandicaps = List.of();
        }
        if (clashingHandicaps == null) {
            clashingHandicaps = List.of();
        }
    }
}
