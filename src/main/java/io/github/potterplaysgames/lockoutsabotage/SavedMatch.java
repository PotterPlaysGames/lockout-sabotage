package io.github.potterplaysgames.lockoutsabotage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What has to survive a restart in the middle of a match, because Bingo carries on with the match. Kept in the
 * world's folder. Written after every change, so it is also right after a crash.
 */
public final class SavedMatch {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Goals each team has completed since its last sabotage. */
    public Map<String, Integer> progress = new HashMap<>();
    /** Sabotages each team has earned. */
    public Map<String, Integer> earned = new HashMap<>();
    /** Whether the hidden square has been decided. */
    public boolean cardSeen;
    /** Null if there is none, or it has been found. */
    public String hiddenSquare;
    /** Which goals have counted already, and who held them last. */
    public Map<String, GoalTracker.Square> squares = new HashMap<>();
    /** The Handicap mod saves who has what, but not which of it came from us. */
    public Map<UUID, List<String>> given = new HashMap<>();

    /** @return an empty one if there is no file, or it cannot be read */
    public static SavedMatch load(Path file) {
        try {
            if (Files.exists(file)) {
                SavedMatch loaded = GSON.fromJson(Files.readString(file), SavedMatch.class);
                if (loaded != null && loaded.progress != null && loaded.earned != null && loaded.given != null
                        && loaded.squares != null) {
                    return loaded;
                }
            }
        } catch (IOException | JsonParseException e) {
            LockoutSabotage.LOGGER.error("Could not read {}, so the sabotage count starts over", file, e);
        }
        return new SavedMatch();
    }

    public void save(Path file) {
        try {
            Files.writeString(file, GSON.toJson(this));
        } catch (IOException e) {
            LockoutSabotage.LOGGER.error("Could not save {}", file, e);
        }
    }
}
