package io.github.potterplaysgames.lockoutsabotage.mixin;

import io.github.potterplaysgames.lockoutsabotage.BingoWall;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notices when Bingo's lobby wall goes to another page. */
@Pseudo
@Mixin(targets = "me.jfenn.bingo.common.state.BingoState", remap = false)
abstract class BingoStateMixin {
    @Inject(at = @At("HEAD"), method = "setMenu")
    private void lockoutsabotage$changedPage(CallbackInfo info) {
        BingoWall.changedPage();
    }
}
