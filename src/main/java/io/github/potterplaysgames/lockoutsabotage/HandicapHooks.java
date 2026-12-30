package io.github.potterplaysgames.lockoutsabotage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.world.item.ItemStack;

/** Where the mixins report to. They cannot be given an object, so this is static. */
public final class HandicapHooks {
    private static ExtraHandicaps extras;

    private HandicapHooks() {
    }

    static void connect(ExtraHandicaps newExtras) {
        extras = newExtras;
    }

    /** @param player null if no player used it */
    public static int wear(ItemStack item, ServerPlayer player, int amount) {
        return extras == null || player == null ? amount : extras.wear(item, player, amount);
    }

    public static void statAwarded(ServerPlayer player, Stat<?> stat) {
        if (extras != null) {
            extras.statAwarded(player, stat);
        }
    }
}
