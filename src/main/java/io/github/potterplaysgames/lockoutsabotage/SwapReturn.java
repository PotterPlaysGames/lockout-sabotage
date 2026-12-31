package io.github.potterplaysgames.lockoutsabotage;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Musical Chairs would be easy to undo by dying, because that puts players back at their bed or team spawn. So until
 * the next swap, victims come back where the last one put them.
 */
final class SwapReturn {
    /** Dying again this soon means something is waiting for them there, so let them go. */
    private static final int TRAPPED_TICKS = 15 * 20;

    private static final class Place {
        final ResourceKey<Level> level;
        final Vec3 position;
        final int until;
        Integer returned;

        Place(ServerPlayer player, int until) {
            this.level = player.level().dimension();
            this.position = player.position();
            this.until = until;
        }
    }

    private final Map<UUID, Place> places = new HashMap<>();
    private int now;

    void tick() {
        now++;
        places.values().removeIf(place -> now >= place.until);
    }

    /** Call this after the swap. */
    void swapped(ServerPlayer player, int ticksToNextSwap) {
        places.put(player.getUUID(), new Place(player, now + ticksToNextSwap));
    }

    void forget(UUID player) {
        places.remove(player);
    }

    void clear() {
        places.clear();
    }

    /** Remembers the place even if the action makes this forget it. */
    void keepWhile(UUID player, Runnable action) {
        Place place = places.get(player);
        action.run();
        if (place != null) {
            places.put(player, place);
        }
    }

    void died(ServerPlayer player) {
        Place place = places.get(player.getUUID());
        if (place != null && place.returned != null && now - place.returned < TRAPPED_TICKS) {
            LockoutSabotage.LOGGER.info("Swap return off: player={} died again too soon", player.getGameProfile().name());
            forget(player.getUUID());
        }
    }

    void respawned(ServerPlayer player) {
        Place place = places.get(player.getUUID());
        ServerLevel level = place == null ? null : player.level().getServer().getLevel(place.level);
        if (level == null) {
            return;
        }
        boolean safe = isSafe(level, player, place.position);
        LockoutSabotage.LOGGER.info("Swap return: player={} safe={}", player.getGameProfile().name(), safe);
        if (!safe) {
            return;
        }
        place.returned = now;
        Vec3 to = place.position;
        player.teleportTo(level, to.x, to.y, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.sendSystemMessage(HandicapEffects.text("musical_chairs.returned"));
    }

    /** Someone may have built there, or poured lava. */
    private static boolean isSafe(ServerLevel level, ServerPlayer player, Vec3 position) {
        AABB space = player.getDimensions(player.getPose()).makeBoundingBox(position);
        return level.noCollision(player, space)
                && level.getBlockStates(space).noneMatch(state -> state.getFluidState().is(FluidTags.LAVA));
    }
}
