package io.github.potterplaysgames.lockoutsabotage.mixin;

import io.github.potterplaysgames.lockoutsabotage.HandicapLink;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops the TrashSlot mod from getting around Kleptomania. TrashSlot is optional: "Pseudo" skips this without it,
 * and {@code require = 0} lets the game start if a new version of it looks different.
 */
@Pseudo
@Mixin(targets = {
        "net.blay09.mods.trashslot.network.MessageTrashSlotClick",
        "net.blay09.mods.trashslot.network.MessageDeleteFromSlot"
}, remap = false)
abstract class TrashSlotMixin {
    @Inject(at = @At("HEAD"), method = "handle", cancellable = true, require = 0)
    private static void lockoutsabotage$keepItems(ServerPlayer player, @Coerce Object message, CallbackInfo info) {
        if (HandicapLink.mustKeepItems(player)) {
            info.cancel();
            // Only a game with an older version of this mod gets here. It may already show the item as gone.
            player.containerMenu.sendAllDataToRemote();
            player.sendOverlayMessage(Component.translatableWithFallback("lockoutsabotage.trash.blocked",
                    "You can't let go of this item!"));
        }
    }
}
