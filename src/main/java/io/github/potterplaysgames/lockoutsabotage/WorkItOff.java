package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.network.TasksPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lets players get rid of a handicap by doing a chore. */
final class WorkItOff {
    private static final int CHECK_TICKS = 10;
    /** Hides its owner's handicaps from them, so the task list may not name them either. */
    private static final String HIDES_HANDICAPS = "anosognosia";

    private final SabotagePool pool;
    private final WorkLog log = new WorkLog();
    private final ChoreCounter counter = new ChoreCounter();
    /** The statistics at the last check. The difference is what they did since. */
    private final Map<UUID, Map<Chore, Integer>> lastTotals = new HashMap<>();
    private final Map<UUID, List<Component>> shown = new HashMap<>();
    private int ticks;

    WorkItOff(SabotagePool pool) {
        this.pool = pool;
    }

    /** Call this after they were given it. */
    void add(ServerPlayer player, String handicap, WorkDifficulty difficulty) {
        log.add(player.getUUID(), handicap, pool.heldBy(player), difficulty);
        count(player); // from here on
        if (!Chore.isCurable(handicap, difficulty)) {
            player.sendSystemMessage(Component.translatable("lockoutsabotage.work.incurable", nameFor(player, handicap)));
        }
        LockoutSabotage.LOGGER.info("Tasks: player={} {}", player.getGameProfile().name(), log.of(player.getUUID()));
        show(player);
    }

    void tick(MinecraftServer server) {
        if (log.isEmpty() && shown.isEmpty() || ++ticks % CHECK_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            log.keepOnly(player.getUUID(), pool.heldBy(player));
            if (log.of(player.getUUID()).isEmpty()) {
                lastTotals.remove(player.getUUID());
            } else {
                count(player);
                log.passTime(player.getUUID(), CHECK_TICKS).forEach(handicap -> tooLate(player, handicap));
            }
            show(player);
        }
    }

    private void count(ServerPlayer player) {
        UUID id = player.getUUID();
        Set<Chore> chores = EnumSet.noneOf(Chore.class);
        log.of(id).stream().filter(job -> job.state() == WorkLog.State.DOING).forEach(job -> chores.add(job.chore()));
        Map<Chore, Integer> before = lastTotals.computeIfAbsent(id, key -> new EnumMap<>(Chore.class));
        before.keySet().retainAll(chores);
        for (Chore chore : chores) {
            int total = counter.total(player, chore);
            Integer last = before.put(chore, total);
            // Statistics can go down if something resets them, which should not undo any work
            if (last != null && total > last) {
                log.progress(id, chore, total - last).forEach(handicap -> finish(player, handicap));
            }
        }
    }

    private void finish(ServerPlayer player, String handicap) {
        pool.cure(player, handicap);
        LockoutSabotage.LOGGER.info("Worked off: player={} handicap={}", player.getGameProfile().name(), handicap);
        player.level().getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("lockoutsabotage.work.done", player.getDisplayName(),
                        pool.name(handicap).copy().withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 1);
    }

    private void tooLate(ServerPlayer player, String handicap) {
        LockoutSabotage.LOGGER.info("Too late: player={} handicap={}", player.getGameProfile().name(), handicap);
        player.sendSystemMessage(Component.translatable("lockoutsabotage.work.too_late", nameFor(player, handicap)));
    }

    /** Sends the list again only if it changed. */
    private void show(ServerPlayer player) {
        List<Component> lines = log.of(player.getUUID()).stream()
                .filter(job -> job.state() == WorkLog.State.DOING) // the others would just stay there
                .map(job -> line(player, job)).toList();
        List<Component> before = lines.isEmpty() ? shown.remove(player.getUUID()) : shown.put(player.getUUID(), lines);
        if (!lines.equals(before == null ? List.of() : before) && ServerPlayNetworking.canSend(player, TasksPayload.TYPE)) {
            ServerPlayNetworking.send(player, new TasksPayload(lines));
        }
    }

    private Component line(ServerPlayer player, WorkLog.Progress job) {
        Component name = nameFor(player, job.handicap());
        Component line = Component.translatable("lockoutsabotage.work." + job.chore().id, name, job.done(), job.goal());
        if (job.ticksLeft() < 0) {
            return line;
        }
        int seconds = (job.ticksLeft() + 19) / 20;
        return Component.translatable("lockoutsabotage.work.timed", line,
                Component.literal("%d:%02d".formatted(seconds / 60, seconds % 60))
                        .withStyle(seconds <= 60 ? ChatFormatting.RED : ChatFormatting.YELLOW));
    }

    private Component nameFor(ServerPlayer player, String handicap) {
        boolean hidden = pool.isSecret(player, handicap) || pool.heldBy(player).contains(HIDES_HANDICAPS);
        return (hidden ? Component.literal("???") : pool.name(handicap).copy()).withStyle(ChatFormatting.RED);
    }

    /** Their tasks are kept, but the list has to be sent again if they come back. */
    void playerLeft(UUID player) {
        shown.remove(player);
    }

    /** Drops every task. The handicaps themselves stay. */
    void clear(MinecraftServer server) {
        log.clear();
        lastTotals.clear();
        counter.clear();
        if (server != null) {
            server.getPlayerList().getPlayers().forEach(this::show);
        }
        shown.clear();
    }
}
