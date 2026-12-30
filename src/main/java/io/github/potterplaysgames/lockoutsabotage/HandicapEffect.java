package io.github.potterplaysgames.lockoutsabotage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;

/** What one of this mod's handicaps does to one player. Each player with it gets their own copy. */
abstract class HandicapEffect {
    /** Every tick while they are alive and playing. */
    void tick(ServerPlayer player) {
    }

    /**
     * Undoes what it did. Also called while they are dead, away or watching, after which it can start again.
     *
     * @param player null if they are not online
     */
    void stop(ServerPlayer player) {
    }

    /** They crafted, ate or killed something, or anything else that Minecraft counts. */
    void statAwarded(ServerPlayer player, Stat<?> stat) {
    }

    void usedBlock(ServerPlayer player, BlockPos pos) {
    }
}
