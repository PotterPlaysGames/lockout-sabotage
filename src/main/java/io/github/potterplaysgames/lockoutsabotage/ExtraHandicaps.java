package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.network.ExtrasPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** This mod's own handicaps, on top of the ones from the Handicap mod. All of them run on the server. */
final class ExtraHandicaps {
    enum Extra {
        /** Everyone can see you glowing and hear your theme music. */
        MAIN_CHARACTER,
        /** Every step squeaks. */
        SQUEAKY_SHOES,
        /** Your coordinates go in chat every few minutes. */
        OVERSHARER,
        LIVE_COMMENTARY,
        PICKY_EATER,
        DELICIOUS,
        /** Tools lose durability faster. */
        CHEAP_TOOLS,
        HOARDER,
        STAGE_FRIGHT,
        BAD_WARRANTY,
        MUSICAL_CHAIRS,
        VAMPIRE;

        final String id = name().toLowerCase(Locale.ROOT);
    }

    private static final int TOOL_WEAR = 3;
    private static final int CHECK_TICKS = 20;
    private static final int GLOW_TICKS = 3 * CHECK_TICKS;
    private static final int THEME_TICKS = 176 * 20; // the length of the "Creator" disc
    private static final float THEME_VOLUME = 2; // carries 32 blocks
    private static final double THEME_RANGE = 32;
    private static final double STEP_LENGTH = 1.8;
    private static final double TELEPORT_DISTANCE = 4;
    private static final int FIRST_SHARE_TICKS = 10 * 20;
    private static final int SHARE_TICKS = 3 * 60 * 20;

    private static final class Victim {
        final EnumSet<Extra> extras = EnumSet.noneOf(Extra.class);
        final Map<Extra, HandicapEffect> effects = new EnumMap<>(Extra.class);
        /** Who can hear the theme music, and when it started for them. */
        final Map<UUID, Integer> listeners = new HashMap<>();
        Vec3 lastPosition;
        double walked;
        int ticksToShare = FIRST_SHARE_TICKS;
    }

    private final Map<UUID, Victim> victims = new HashMap<>();
    /** What each player's game was last told they have. Players with nothing are not in here. */
    private final Map<UUID, List<String>> shown = new HashMap<>();
    private final SwapReturn returns = new SwapReturn();
    private final SabotageConfig config;
    private int now;

    ExtraHandicaps(SabotageConfig config) {
        this.config = config;
        HandicapHooks.connect(this);
    }

    /** @return null if the handicap works another way */
    private HandicapEffect newEffect(Extra extra) {
        return switch (extra) {
            case LIVE_COMMENTARY -> new HandicapEffects.LiveCommentary();
            case PICKY_EATER -> new HandicapEffects.PickyEater();
            case DELICIOUS -> new HandicapEffects.Delicious();
            case HOARDER -> new HandicapEffects.Hoarder();
            case STAGE_FRIGHT -> new HandicapEffects.StageFright();
            case BAD_WARRANTY -> new HandicapEffects.BadWarranty();
            case MUSICAL_CHAIRS -> new HandicapEffects.MusicalChairs(returns);
            case VAMPIRE -> new HandicapEffects.Vampire(() -> config.vampireKills);
            case MAIN_CHARACTER, SQUEAKY_SHOES, OVERSHARER, CHEAP_TOOLS -> null;
        };
    }

    static Extra byId(String id) {
        return Arrays.stream(Extra.values()).filter(extra -> extra.id.equals(id)).findFirst().orElse(null);
    }

    static Component name(Extra extra) {
        return Component.translatable("lockoutsabotage.handicap." + extra.id + ".name");
    }

    static Component description(Extra extra) {
        return Component.translatable("lockoutsabotage.handicap." + extra.id + ".desc");
    }

    boolean has(ServerPlayer player, Extra extra) {
        Victim victim = victims.get(player.getUUID());
        return victim != null && victim.extras.contains(extra);
    }

    /** @return false if they already had it */
    boolean give(ServerPlayer player, Extra extra) {
        Victim victim = victims.computeIfAbsent(player.getUUID(), id -> new Victim());
        if (!victim.extras.add(extra)) {
            return false;
        }
        HandicapEffect effect = newEffect(extra);
        if (effect != null) {
            victim.effects.put(extra, effect);
        }
        player.sendOverlayMessage(Component.translatable("lockoutsabotage.handicap.new",
                name(extra).copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
        // Handicap's list only shows what it does in the inventory, so say it here too
        player.sendSystemMessage(name(extra).copy().withStyle(ChatFormatting.RED).append(": ")
                .append(description(extra).copy().withStyle(ChatFormatting.GRAY)));
        return true;
    }

    void clear(MinecraftServer server, UUID id) {
        for (Extra extra : Extra.values()) {
            remove(server, id, extra);
        }
    }

    void remove(MinecraftServer server, UUID id, Extra extra) {
        Victim victim = victims.get(id);
        if (victim == null || !victim.extras.remove(extra)) {
            return;
        }
        if (victim.extras.isEmpty()) {
            victims.remove(id);
        }
        HandicapEffect effect = victim.effects.remove(extra);
        if (effect != null) {
            effect.stop(server.getPlayerList().getPlayer(id));
        }
        if (extra == Extra.MUSICAL_CHAIRS) {
            returns.forget(id);
        }
        if (extra == Extra.MAIN_CHARACTER) {
            // A copy, because stopping the music changes the list
            List.copyOf(victim.listeners.keySet())
                    .forEach(listener -> stopTheme(server.getPlayerList().getPlayer(listener)));
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                player.removeEffect(MobEffects.GLOWING);
            }
        }
    }

    void clearAll(MinecraftServer server) {
        List.copyOf(victims.keySet()).forEach(id -> clear(server, id));
        returns.clear();
    }

    /** @param loses whether dying takes their handicaps away */
    void playerDied(ServerPlayer player, boolean loses) {
        returns.died(player);
        if (loses) {
            // Dying does not undo the last swap, even though there won't be another one
            returns.keepWhile(player.getUUID(), () -> clear(player.level().getServer(), player.getUUID()));
        }
    }

    void respawned(ServerPlayer player) {
        returns.respawned(player);
    }

    int wear(ItemStack item, ServerPlayer player, int amount) {
        // Armor and shields can be worn, so this leaves only tools and weapons
        return has(player, Extra.CHEAP_TOOLS) && !item.has(DataComponents.EQUIPPABLE) ? amount * TOOL_WEAR : amount;
    }

    void statAwarded(ServerPlayer player, Stat<?> stat) {
        effectsOn(player).forEach(effect -> effect.statAwarded(player, stat));
    }

    void usedBlock(ServerPlayer player, BlockPos pos) {
        effectsOn(player).forEach(effect -> effect.usedBlock(player, pos));
    }

    /** A copy, because an effect can kill the player, and that can take their handicaps away. */
    private List<HandicapEffect> effectsOn(ServerPlayer player) {
        Victim victim = victims.get(player.getUUID());
        return victim == null ? List.of() : List.copyOf(victim.effects.values());
    }

    void tick(MinecraftServer server) {
        now++;
        returns.tick();
        // A copy for the same reason as above
        Map.copyOf(victims).forEach((id, victim) -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || !player.isAlive() || player.isSpectator()) {
                victim.lastPosition = null;
                // Everything it changed goes back to normal until they return
                victim.effects.values().forEach(effect -> effect.stop(player));
                return;
            }
            if (victim.extras.contains(Extra.MAIN_CHARACTER) && now % CHECK_TICKS == 0) {
                // Short and renewed, so it wears off by itself if the server crashes
                player.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, false, false, false));
                playTheme(server, player, victim);
            }
            if (victim.extras.contains(Extra.SQUEAKY_SHOES)) {
                squeak(player, victim);
            }
            if (victim.extras.contains(Extra.OVERSHARER) && --victim.ticksToShare <= 0) {
                victim.ticksToShare = SHARE_TICKS;
                shareLocation(server, player);
            }
            effectsOn(player).forEach(effect -> effect.tick(player));
        });
        server.getPlayerList().getPlayers().forEach(this::show);
    }

    /** Sends the list for Handicap's screens again only if it changed. */
    private void show(ServerPlayer player) {
        UUID id = player.getUUID();
        Victim victim = victims.get(id);
        List<String> ids = victim == null ? List.of() : victim.extras.stream().map(extra -> extra.id).toList();
        List<String> before = ids.isEmpty() ? shown.remove(id) : shown.put(id, ids);
        if (!ids.equals(before == null ? List.of() : before) && ServerPlayNetworking.canSend(player, ExtrasPayload.TYPE)) {
            ServerPlayNetworking.send(player, new ExtrasPayload(ids));
        }
    }

    /** They keep their handicaps, but the list has to be sent again if they come back. */
    void playerLeft(UUID player) {
        shown.remove(player);
    }

    private void playTheme(MinecraftServer server, ServerPlayer star, Victim victim) {
        victim.listeners.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer listener : server.getPlayerList().getPlayers()) {
            boolean inRange = listener.level() == star.level() && listener.distanceTo(star) <= THEME_RANGE;
            Integer started = victim.listeners.get(listener.getUUID());
            if (!inRange) {
                if (started != null) {
                    stopTheme(listener);
                }
            } else if (started == null || now - started >= THEME_TICKS) {
                victim.listeners.put(listener.getUUID(), now);
                listener.connection.send(new ClientboundSoundEntityPacket(SoundEvents.MUSIC_DISC_CREATOR,
                        SoundSource.RECORDS, star, THEME_VOLUME, 1, star.getRandom().nextLong()));
            }
        }
    }

    /** Stopping works by sound, not by source, so any other star nearby has to start again for this listener. */
    private void stopTheme(ServerPlayer listener) {
        if (listener != null) {
            listener.connection.send(new ClientboundStopSoundPacket(
                    SoundEvents.MUSIC_DISC_CREATOR.value().location(), SoundSource.RECORDS));
            victims.values().forEach(victim -> victim.listeners.remove(listener.getUUID()));
        }
    }

    private static void squeak(ServerPlayer player, Victim victim) {
        Vec3 position = player.position();
        double moved = victim.lastPosition == null ? 0 : position.subtract(victim.lastPosition).horizontalDistance();
        victim.lastPosition = position;
        if (!player.onGround() || player.isPassenger() || moved > TELEPORT_DISTANCE) {
            return;
        }
        victim.walked += moved;
        if (victim.walked >= STEP_LENGTH) {
            victim.walked = 0;
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RABBIT_AMBIENT,
                    SoundSource.PLAYERS, 2, 1.3F + player.getRandom().nextFloat() * 0.4F);
        }
    }

    private static void shareLocation(MinecraftServer server, ServerPlayer player) {
        BlockPos at = player.blockPosition();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("lockoutsabotage.handicap.oversharer.share",
                player.getDisplayName(), at.getX(), at.getY(), at.getZ(),
                player.level().dimension().identifier().getPath().replace('_', ' ')).withStyle(ChatFormatting.AQUA), false);
    }
}
