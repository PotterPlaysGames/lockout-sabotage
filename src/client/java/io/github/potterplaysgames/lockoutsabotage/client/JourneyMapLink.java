package io.github.potterplaysgames.lockoutsabotage.client;

import com.handicap.client.Prosopagnosia;
import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import io.github.potterplaysgames.lockoutsabotage.WorldFolders;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.io.File;
import java.util.Objects;
import java.util.UUID;

/**
 * For the JourneyMap mod, which is optional. Starts a new map for every world that Bingo makes, and shows the same
 * faces on the map as in the world during Prosopagnosia. The JourneyMap mixins call this.
 */
public final class JourneyMapLink {
    /** Null to leave JourneyMap's folder alone. It can ask from its own threads. */
    private static volatile String worldId;
    /** The world that the player goes to next. Until then, they still see the old one. */
    private static String nextWorldId;
    private static volatile Opened opened;

    private record Opened(File original, String id, File folder) {
    }

    private JourneyMapLink() {
    }

    // --- A map for each world ---

    static void setWorldId(String id) {
        nextWorldId = WorldFolders.check(id);
        if (Minecraft.getInstance().level == null) {
            worldId = nextWorldId;
        }
    }

    /** JourneyMap does not notice when the new world has the same name as the old one, such as the Overworld. */
    static void levelChanged() {
        if (Objects.equals(worldId, nextWorldId)) {
            return;
        }
        if (FabricLoader.getInstance().isModLoaded("journeymap")) {
            try {
                // Saves the old map. It starts again by itself within a second.
                Class<?> client = Class.forName("journeymap.client.JourneymapClient");
                client.getMethod("stopMapping").invoke(client.getMethod("getInstance").invoke(null));
            } catch (ReflectiveOperationException | LinkageError e) {
                LockoutSabotage.LOGGER.warn("JourneyMap may show the map of earlier rounds", e);
            }
        }
        worldId = nextWorldId;
    }

    /** Where JourneyMap should save the map, instead of in the original folder. */
    public static File folderFor(File original) {
        String id = worldId;
        if (original == null || id == null) {
            return original;
        }
        // JourneyMap asks for this all the time
        Opened last = opened;
        if (last == null || !last.original.equals(original) || !last.id.equals(id)) {
            File folder = WorldFolders.open(original, id);
            if (folder == null) {
                return original;
            }
            last = new Opened(original, id, folder);
            opened = last;
        }
        return last.folder;
    }

    // --- Prosopagnosia ---

    /** What this looks like to the player. JourneyMap builds its icons and names from it. */
    public static LivingEntity shown(LivingEntity entity) {
        // The disguises have an id too, but are not in the world. They must not get another disguise.
        if (!Prosopagnosia.active() || !Minecraft.getInstance().isSameThread()
                || entity.level().getEntity(entity.getId()) != entity) {
            return entity;
        }
        if (!(Prosopagnosia.disguise(entity) instanceof LivingEntity disguise) || disguise == entity) {
            return entity;
        }
        disguise.setUUID(entity.getUUID()); // villagers all share one, and JourneyMap would only show the last
        if (disguise instanceof RemotePlayer) {
            disguise.setCustomName(Component.literal("???")); // what Handicap calls real players
        }
        return disguise;
    }

    /** A disguise only moves when it is drawn in the world, so move it before it is drawn on the map. */
    public static void move(LivingEntity shown) {
        if (shown != null && Prosopagnosia.active()) {
            Entity real = shown.level().getEntity(shown.getId());
            if (real != null && real != shown) {
                Prosopagnosia.disguise(real);
            }
        }
    }

    /** JourneyMap gets the faces of players itself, so it misses what Handicap does to them. Null to allow it. */
    public static Identifier hiddenFace(UUID player) {
        if (!Prosopagnosia.hides(player)) {
            return null;
        }
        try {
            return (Identifier) Class.forName("journeymap.client.texture.IgnSkin").getMethod("getDefault").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
