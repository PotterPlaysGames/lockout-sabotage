package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldFoldersTest {
    private static String id(int number) {
        return String.format("%016x", number);
    }

    @Test
    void onlyDeletesTheFoldersOfOldWorlds(@TempDir Path parent) throws IOException {
        Files.createDirectories(parent.resolve("overworld"));
        Files.createDirectories(parent.resolve("world-of-mine"));
        for (int i = 1; i <= 5; i++) {
            File folder = WorldFolders.open(parent.toFile(), id(i));
            Files.createDirectories(folder.toPath().resolve("overworld/day"));
            Files.writeString(folder.toPath().resolve("overworld/day/0,0.png"), "map");
            assertTrue(folder.setLastModified(i * 1000L));
        }
        assertTrue(Files.exists(parent.resolve("overworld")));
        assertTrue(Files.exists(parent.resolve("world-of-mine")));
        assertFalse(Files.exists(parent.resolve("world-" + id(1))));
        assertFalse(Files.exists(parent.resolve("world-" + id(2))));
        for (int i = 3; i <= 5; i++) {
            assertTrue(Files.exists(parent.resolve("world-" + id(i) + "/overworld/day/0,0.png")));
        }
    }

    @Test
    void onlyAcceptsItsOwnIds() {
        assertEquals(id(1), WorldFolders.check(id(1)));
        assertNull(WorldFolders.check("../../../saves/00"));
        assertNull(WorldFolders.check(null));
    }
}
