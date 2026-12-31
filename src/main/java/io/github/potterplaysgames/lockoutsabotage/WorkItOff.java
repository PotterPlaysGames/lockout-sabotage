package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.network.TasksPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** Lets players get rid of a handicap by doing a task. Counts with Minecraft's own statistics where it can. */
final class WorkItOff {
    private static final int CHECK_TICKS = 10;
    /** Hides its owner's handicaps from them, so the task list may not name them either. */
    private static final String HIDES_HANDICAPS = "anosognosia";

    private final SabotagePool pool;
    private final WorkLog log;
    /** The statistics at the last check. The difference is what they did since. */
    private final Map<UUID, Map<WorkTask, Integer>> lastTotals = new HashMap<>();
    private final Map<UUID, List<Component>> shown = new HashMap<>();
    private int ticks;

    WorkItOff(SabotagePool pool, RandomGenerator random) {
        this.pool = pool;
        this.log = new WorkLog(random);
    }

    /** Call this after they were given it. */
    void add(ServerPlayer player, String handicap, WorkDifficulty difficulty) {
        lastTotals.computeIfAbsent(player.getUUID(), id -> totals(player));
        log.add(player.getUUID(), handicap, pool.heldBy(player), difficulty);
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
            }
            show(player);
        }
    }

    private void count(ServerPlayer player) {
        Map<WorkTask, Integer> now = totals(player);
        Map<WorkTask, Integer> before = lastTotals.put(player.getUUID(), now);
        if (before != null) {
            // Statistics can go down if something resets them, which should not undo any work
            now.forEach((task, total) -> progress(player, task, Math.max(0, total - before.get(task))));
        }
    }

    private static Map<WorkTask, Integer> totals(ServerPlayer player) {
        Map<WorkTask, Integer> totals = new EnumMap<>(WorkTask.class);
        totals.put(WorkTask.KILL, stat(player, Stats.MOB_KILLS));
        totals.put(WorkTask.TRAVEL, stat(player, Stats.WALK_ONE_CM) + stat(player, Stats.SPRINT_ONE_CM)
                + stat(player, Stats.CROUCH_ONE_CM) + stat(player, Stats.SWIM_ONE_CM)
                + stat(player, Stats.WALK_ON_WATER_ONE_CM) + stat(player, Stats.WALK_UNDER_WATER_ONE_CM));
        totals.put(WorkTask.JUMP, stat(player, Stats.JUMP));
        totals.put(WorkTask.SNEAK, stat(player, Stats.CROUCH_TIME));
        totals.put(WorkTask.BREED, stat(player, Stats.ANIMALS_BRED));
        totals.put(WorkTask.FISH, stat(player, Stats.FISH_CAUGHT));
        return totals;
    }

    private static int stat(ServerPlayer player, Identifier id) {
        return player.getStats().getValue(Stats.CUSTOM.get(id));
    }

    /** Minecraft only has a statistic for each kind of block, so this one is counted by event. */
    void blockMined(ServerPlayer player) {
        progress(player, WorkTask.MINE, 1);
    }

    private void progress(ServerPlayer player, WorkTask task, int steps) {
        for (String handicap : log.progress(player.getUUID(), task, steps)) {
            pool.cure(player, handicap);
            LockoutSabotage.LOGGER.info("Worked off: player={} handicap={}", player.getGameProfile().name(), handicap);
            player.level().getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("lockoutsabotage.work.done", player.getDisplayName(),
                            pool.name(handicap).copy().withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)), false);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 1);
        }
    }

    /** Sends the list again only if it changed. */
    private void show(ServerPlayer player) {
        boolean hideNames = pool.heldBy(player).contains(HIDES_HANDICAPS);
        List<Component> lines = log.of(player.getUUID()).stream().<Component>map(job ->
                Component.translatable("lockoutsabotage.work." + job.task().id,
                        (hideNames ? Component.literal("???") : pool.name(job.handicap()).copy())
                                .withStyle(ChatFormatting.RED),
                        job.done(), job.goal())).toList();
        List<Component> before = lines.isEmpty() ? shown.remove(player.getUUID()) : shown.put(player.getUUID(), lines);
        if (!lines.equals(before == null ? List.of() : before) && ServerPlayNetworking.canSend(player, TasksPayload.TYPE)) {
            ServerPlayNetworking.send(player, new TasksPayload(lines));
        }
    }

    /** Their tasks are kept, but the list has to be sent again if they come back. */
    void playerLeft(UUID player) {
        shown.remove(player);
    }

    /** Drops every task. The handicaps themselves stay. */
    void clear(MinecraftServer server) {
        log.clear();
        lastTotals.clear();
        if (server != null) {
            server.getPlayerList().getPlayers().forEach(this::show);
        }
        shown.clear();
    }
}
