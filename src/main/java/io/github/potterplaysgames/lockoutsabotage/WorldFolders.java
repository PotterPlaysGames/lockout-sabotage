package io.github.potterplaysgames.lockoutsabotage;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Comparator;
import java.util.regex.Pattern;

/** Gives each world a folder of its own, inside the one that a map mod would have used for all of them. */
public final class WorldFolders {
    private static final String NAME = "world-";
    /** The id comes from the server and ends up in a path, so accept nothing else. */
    private static final Pattern VALID_ID = Pattern.compile("[0-9a-f]{16}");
    /** Earlier worlds never come back, and their terrain can take a lot of space. */
    private static final int KEEP = 3;

    private WorldFolders() {
    }

    /** @return null if this is not a valid id */
    public static String check(String id) {
        return id != null && VALID_ID.matcher(id).matches() ? id : null;
    }

    /** Also deletes the ones of old worlds. Returns null if it could not make the folder. */
    public static File open(File original, String id) {
        File folder = new File(original, NAME + id);
        // Now, so it counts as the newest one
        if (!folder.isDirectory() && !folder.mkdirs()) {
            return null;
        }
        folder.setLastModified(System.currentTimeMillis());
        File[] worlds = original.listFiles(file -> file.isDirectory() && file.getName().startsWith(NAME)
                && check(file.getName().substring(NAME.length())) != null);
        if (worlds != null) {
            Arrays.sort(worlds, Comparator.comparingLong(File::lastModified).reversed());
            Arrays.stream(worlds).filter(world -> !world.equals(folder)).skip(KEEP - 1).forEach(WorldFolders::delete);
        }
        return folder;
    }

    /** Skips any files that are still in use. Never follows links out of the folder. */
    private static void delete(File file) {
        File[] files = Files.isSymbolicLink(file.toPath()) ? null : file.listFiles();
        if (files != null) {
            Arrays.stream(files).forEach(WorldFolders::delete);
        }
        file.delete();
    }
}
