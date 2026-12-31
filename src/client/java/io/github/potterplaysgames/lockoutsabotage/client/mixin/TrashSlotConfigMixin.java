package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import com.handicap.Handicap;
import com.handicap.client.ClientState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides the TrashSlot mod's slot and turns off its keys during Kleptomania. It already does both when it has no way
 * to delete items. TrashSlotMixin does the same on the server, and explains why this is optional.
 */
@Pseudo
@Mixin(targets = "net.blay09.mods.trashslot.TrashSlotConfig", remap = false)
abstract class TrashSlotConfigMixin {
    @Inject(at = @At("HEAD"), method = {"getDeletionProvider", "getCreativeDeletionProvider"}, cancellable = true,
            require = 0)
    private static void lockoutsabotage$noTrash(CallbackInfoReturnable<Object> info) {
        if (ClientState.has(Handicap.KLEPTOMANIA)) {
            info.setReturnValue(null);
        }
    }
}
