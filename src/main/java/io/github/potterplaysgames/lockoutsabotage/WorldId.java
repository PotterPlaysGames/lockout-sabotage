package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.network.WorldIdPayload;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ThreadLocalRandom;

/** Gives every world that Bingo makes its own id, for map mods. */
final class WorldId {
    private static final Identifier FIRST = LockoutSabotage.id("before_distant_horizons");
    /** Only there if Bingo has run with a lobby in this world, which is also when it makes new worlds. */
    private static final ResourceKey<Level> LOBBY_LEVEL =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("bingo", "lobby"));
    private static final String LOBBY = "dimensions/bingo/lobby";
    private static final String TERRAIN = "dimensions/minecraft/overworld/data/DistantHorizons.sqlite";

    /** Null for an ordinary world where Distant Horizons already has terrain, so that it keeps it. */
    private String id;
    private boolean loadedOnce;

    void register() {
        PayloadTypeRegistry.clientboundConfiguration().register(WorldIdPayload.TYPE, WorldIdPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WorldIdPayload.TYPE, WorldIdPayload.CODEC);

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            loadedOnce = false;
            id = read(server);
            if (id == null && (Files.exists(worldFolder(server).resolve(LOBBY))
                    || !Files.exists(worldFolder(server).resolve(TERRAIN)))) {
                change(server);
            }
            DistantHorizonsLink.setWorldId(id);
        });
        // Distant Horizons opens its folder in the same event
        ServerLevelEvents.LOAD.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        ServerLevelEvents.LOAD.register(FIRST, (server, level) -> {
            if (level.dimension() != Level.OVERWORLD) {
                return;
            }
            if (loadedOnce) {
                // It only loads again when Bingo replaced it
                change(server);
                DistantHorizonsLink.setWorldId(id);
                server.getPlayerList().getPlayers().stream()
                        .filter(player -> ServerPlayNetworking.canSend(player, WorldIdPayload.TYPE))
                        .forEach(player -> ServerPlayNetworking.send(player, new WorldIdPayload(id, true)));
            }
            loadedOnce = true;
        });
        // Before they join, because their game opens the folder as soon as they do
        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (id != null && ServerConfigurationNetworking.canSend(handler, WorldIdPayload.TYPE)) {
                ServerConfigurationNetworking.send(handler, new WorldIdPayload(id, server.getLevel(LOBBY_LEVEL) != null));
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DistantHorizonsLink.setWorldId(null));
    }

    private void change(MinecraftServer server) {
        id = String.format("%016x", ThreadLocalRandom.current().nextLong());
        LockoutSabotage.LOGGER.info("New world: id={}", id);
        try {
            Files.writeString(file(server), id);
        } catch (IOException e) {
            LockoutSabotage.LOGGER.error("Could not save the id of this world", e);
        }
    }

    private static String read(MinecraftServer server) {
        try {
            return Files.exists(file(server)) ? Files.readString(file(server)).strip() : null;
        } catch (IOException e) {
            LockoutSabotage.LOGGER.error("Could not read the id of this world", e);
            return null;
        }
    }

    private static Path worldFolder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT);
    }

    private static Path file(MinecraftServer server) {
        return worldFolder(server).resolve(LockoutSabotage.MOD_ID + "-world-id.txt");
    }
}
