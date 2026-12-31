package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import io.github.potterplaysgames.lockoutsabotage.client.JourneyMapLink;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;

/** Gives every world that Bingo makes its own map. TrashSlotMixin explains why this is optional. */
@Pseudo
@Mixin(targets = "journeymap.client.io.FileHandler", remap = false)
abstract class JourneyMapFolderMixin {
    @Inject(at = @At("RETURN"), method = "getJMWorldDirForWorldId", cancellable = true, require = 0)
    private static void lockoutsabotage$ownFolder(CallbackInfoReturnable<File> info) {
        info.setReturnValue(JourneyMapLink.folderFor(info.getReturnValue()));
    }
}
