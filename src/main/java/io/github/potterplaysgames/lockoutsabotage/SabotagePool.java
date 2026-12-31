package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.ExtraHandicaps.Extra;
import io.github.potterplaysgames.lockoutsabotage.network.ExtrasPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything a player can be sabotaged with: the Handicap mod's handicaps and this mod's own. */
final class SabotagePool {
    private final HandicapLink handicaps = new HandicapLink();
    private final ExtraHandicaps extras;
    private final SabotageConfig config;
    private final ClashRules clashes;
    /** Handicaps that each player may not know the name of. */
    private final Map<UUID, Set<String>> secrets = new HashMap<>();
    /** What each player's game was last told. Players with nothing are not in here. */
    private final Map<UUID, ExtrasPayload> shown = new HashMap<>();

    SabotagePool(SabotageConfig config) {
        this.config = config;
        this.extras = new ExtraHandicaps(config);
        this.clashes = new ClashRules(config.clashingHandicaps);
    }

    boolean isStackingOn() {
        return handicaps.isStackingOn();
    }

    boolean isSyncOn() {
        return handicaps.isSyncOn();
    }

    /** Every handicap there is, including ones that are turned off. */
    List<String> all() {
        List<String> all = new ArrayList<>(handicaps.all());
        for (Extra extra : Extra.values()) {
            all.add(extra.id);
        }
        return all;
    }

    /** False if it is turned off in Handicap's own settings. */
    boolean isEnabled(String id) {
        return ExtraHandicaps.byId(id) != null || handicaps.isEnabled(id);
    }

    boolean mayChangeSettings(ServerPlayer player) {
        return handicaps.mayChangeSettings(player);
    }

    boolean exists(String id) {
        return ExtraHandicaps.byId(id) != null || handicaps.exists(id);
    }

    Component name(String id) {
        Extra extra = ExtraHandicaps.byId(id);
        return extra != null ? ExtraHandicaps.name(extra) : handicaps.name(id);
    }

    Component description(String id) {
        Extra extra = ExtraHandicaps.byId(id);
        return extra != null ? ExtraHandicaps.description(extra) : handicaps.description(id);
    }

    /** Everything that is enabled, not excluded, and can be given to at least one of the opponents. */
    List<String> usableAgainst(Collection<ServerPlayer> opponents) {
        List<String> usable = all();
        usable.removeIf(id -> !isEnabled(id) || config.excludedHandicaps.contains(id)
                || !opponents.isEmpty() && opponents.stream().noneMatch(player -> canGive(player, id)));
        return usable;
    }

    /** Everything at least one of these players has. */
    List<String> heldByAny(Collection<ServerPlayer> players) {
        return all().stream().filter(id -> players.stream().anyMatch(player -> has(player, id))).toList();
    }

    List<String> heldBy(ServerPlayer player) {
        return heldByAny(List.of(player));
    }

    private boolean has(ServerPlayer player, String id) {
        Extra extra = ExtraHandicaps.byId(id);
        return extra != null ? extras.has(player, extra) : handicaps.heldBy(player).contains(id);
    }

    void cure(ServerPlayer player, String id) {
        Extra extra = ExtraHandicaps.byId(id);
        if (extra != null) {
            extras.remove(player.level().getServer(), player.getUUID(), extra);
        } else if (has(player, id)) {
            handicaps.remove(player, id);
        }
    }

    /** False if they already have it, or it would be too much with what they have. */
    boolean canGive(ServerPlayer player, String id) {
        if (has(player, id)) {
            return false;
        }
        // With stacking off the new one replaces the old one, so there is nothing to clash with
        return !config.avoidClashes || !handicaps.isStackingOn() || !clashes.clashes(heldBy(player), id);
    }

    /**
     * With Handicap's stacking off, a new one replaces the old one, whichever mod each came from.
     *
     * @param secret whether to keep them from knowing what it is
     * @return false if they could not be given it
     */
    boolean give(ServerPlayer player, String id, boolean secret) {
        if (!canGive(player, id)) {
            return false;
        }
        Set<String> secretsNow = secrets.computeIfAbsent(player.getUUID(), key -> new HashSet<>());
        if (secret) {
            secretsNow.add(id);
            show(player); // first, or its name could be in their list for a moment
        } else {
            secretsNow.remove(id);
        }
        if (!add(player, id, secret)) {
            secretsNow.remove(id);
            return false;
        }
        if (secret) {
            // Also takes the place of Handicap's own message, which has the name in it
            player.sendOverlayMessage(Component.translatable("lockoutsabotage.handicap.new", unknownName()));
        }
        return true;
    }

    private boolean add(ServerPlayer player, String id, boolean secret) {
        Extra extra = ExtraHandicaps.byId(id);
        if (extra == null) {
            boolean added = handicaps.give(player, id);
            if (added && !handicaps.isStackingOn()) {
                extras.clear(player.level().getServer(), player.getUUID());
            }
            return added;
        }
        if (!handicaps.isStackingOn()) {
            handicaps.removeAll(player);
            extras.clear(player.level().getServer(), player.getUUID());
        }
        return extras.give(player, extra, secret);
    }

    /** Whether this player is not supposed to know that they have it. */
    boolean isSecret(ServerPlayer player, String id) {
        return secrets.getOrDefault(player.getUUID(), Set.of()).contains(id);
    }

    /** What a secret handicap is called. */
    static Component unknownName() {
        return Component.literal("???").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    /** Sends what Handicap's lists need, but only if it changed. */
    private void show(ServerPlayer player) {
        UUID id = player.getUUID();
        ExtrasPayload now = new ExtrasPayload(extras.heldBy(id),
                secrets.getOrDefault(id, Set.of()).stream().sorted().toList());
        ExtrasPayload nothing = new ExtrasPayload(List.of(), List.of());
        ExtrasPayload before = now.equals(nothing) ? shown.remove(id) : shown.put(id, now);
        if (!now.equals(before == null ? nothing : before) && ServerPlayNetworking.canSend(player, ExtrasPayload.TYPE)) {
            ServerPlayNetworking.send(player, now);
        }
    }

    void usedBlock(ServerPlayer player, BlockPos pos) {
        extras.usedBlock(player, pos);
    }

    void playerLeft(UUID player) {
        shown.remove(player); // they keep what they have, but it has to be sent again if they come back
    }

    void tick(MinecraftServer server) {
        extras.tick(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Set<String> secret = secrets.get(player.getUUID());
            if (secret != null) {
                secret.removeIf(id -> !has(player, id));
                if (secret.isEmpty()) {
                    secrets.remove(player.getUUID());
                }
            }
            show(player);
        }
    }

    /** Handicap clears its own on death if it is set to. Ours follow the same setting. */
    void playerDied(ServerPlayer player) {
        extras.playerDied(player, !handicaps.isKeptOnDeath());
    }

    void playerRespawned(ServerPlayer player) {
        extras.respawned(player);
    }

    void saveTo(SavedMatch saved) {
        saved.given = handicaps.given();
    }

    /** After a crash, Handicap still has what we gave. Takes it back, like a normal stop does. */
    void removeLeftovers(MinecraftServer server, SavedMatch saved) {
        handicaps.restoreGiven(saved.given);
        removeAllGiven(server);
    }

    void removeAllGiven(MinecraftServer server) {
        handicaps.removeAllGiven(server);
        extras.clearAll(server);
        secrets.clear();
    }
}
