package io.github.potterplaysgames.lockoutsabotage;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerLevel;

import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.regex.Pattern;

/**
 * Stops the Distant Horizons mod from showing the terrain of earlier rounds. It saves what it has seen in one folder
 * per dimension. On a server it cannot tell a new world from the old one, and for the host, Bingo leaves the folder
 * when it makes a new world. So this gives every world a folder of its own, inside the one it would have used.
 *
 * <p>Uses the hook that Distant Horizons has for this, through reflection because the mod is optional.
 */
public final class DistantHorizonsLink {
    private static final String API = "com.seibel.distanthorizons.api.";
    private static final String FOLDER = "world-";
    /** The id comes from the server and ends up in a path, so accept nothing else. */
    private static final Pattern VALID_ID = Pattern.compile("[0-9a-f]{16}");
    /** Earlier worlds never come back, and their terrain can take a lot of space. */
    private static final int KEEP = 3;

    /** Null to leave the folder alone. Distant Horizons can ask from its own threads. */
    private static volatile String worldId;

    private DistantHorizonsLink() {
    }

    public static void setWorldId(String id) {
        worldId = id != null && VALID_ID.matcher(id).matches() ? id : null;
    }

    static void register() {
        if (!FabricLoader.getInstance().isModLoaded("distanthorizons")) {
            return;
        }
        try {
            Class<?> hook = Class.forName(API + "interfaces.override.levelHandling.IDhApiSaveStructure");
            InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
                case "overrideFilePath" -> folderFor((File) args[0]);
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "Lockout Sabotage world folders";
                default -> InvocationHandler.invokeDefault(proxy, method, args);
            };
            Object ours = Proxy.newProxyInstance(hook.getClassLoader(), new Class<?>[]{hook}, handler);
            Object overrides = Class.forName(API + "DhApi").getField("overrides").get(null);
            Class<?> overridable = Class.forName(API + "interfaces.override.IDhApiOverrideable");
            Class.forName("com.seibel.distanthorizons.coreapi.interfaces.dependencyInjection.IOverrideInjector")
                    .getMethod("bind", Class.class, overridable).invoke(overrides, hook, ours);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LockoutSabotage.LOGGER.warn("Distant Horizons may show terrain from earlier rounds", e);
        }
    }

    /**
     * Makes it let go of a world that Bingo replaced. Otherwise it keeps working on the old one, and the new one
     * gets little or no far terrain. Its public API has no way to do this.
     */
    public static void worldClosed(ServerLevel level) {
        if (!FabricLoader.getInstance().isModLoaded("distanthorizons")) {
            return;
        }
        try {
            Object wrapper = Class.forName("com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper")
                    .getMethod("getWrapper", ServerLevel.class).invoke(null, level);
            Class<?> events = Class.forName("com.seibel.distanthorizons.core.api.internal.ServerApi");
            Class<?> wrapperType = Class.forName(
                    "com.seibel.distanthorizons.core.wrapperInterfaces.world.IServerLevelWrapper");
            events.getMethod("serverLevelUnloadEvent", wrapperType)
                    .invoke(events.getField("INSTANCE").get(null), wrapper);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LockoutSabotage.LOGGER.warn("Distant Horizons may stop showing far terrain", e);
        }
    }

    /** @return null to leave it alone */
    private static File folderFor(File original) {
        String id = worldId;
        if (id == null) {
            return null;
        }
        File folder = new File(original, FOLDER + id);
        // Now, so it counts as the newest one
        if (!folder.isDirectory() && !folder.mkdirs()) {
            return null;
        }
        folder.setLastModified(System.currentTimeMillis());
        deleteOld(original.toPath());
        return folder;
    }

    private static void deleteOld(Path parent) {
        File[] worlds = parent.toFile().listFiles(file -> file.isDirectory() && file.getName().startsWith(FOLDER)
                && VALID_ID.matcher(file.getName().substring(FOLDER.length())).matches());
        if (worlds == null) {
            return;
        }
        Arrays.sort(worlds, Comparator.comparingLong(File::lastModified).reversed());
        Arrays.stream(worlds).skip(KEEP).forEach(DistantHorizonsLink::deleteFolder);
    }

    /** Only the files directly in it, which is all Distant Horizons makes. Skips any that are still in use. */
    private static void deleteFolder(File folder) {
        File[] files = folder.listFiles(File::isFile);
        if (files != null) {
            Arrays.stream(files).forEach(File::delete);
        }
        folder.delete();
    }
}
