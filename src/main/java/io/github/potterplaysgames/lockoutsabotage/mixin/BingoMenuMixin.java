package io.github.potterplaysgames.lockoutsabotage.mixin;

import io.github.potterplaysgames.lockoutsabotage.BingoWall;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets our page take the place of Bingo's own on the lobby wall. Bingo has no API for adding pages. */
@Pseudo
@Mixin(targets = "me.jfenn.bingo.common.menu.MenuInstance", remap = false)
abstract class BingoMenuMixin {
    @Unique
    private boolean lockoutsabotage$emptied;

    /** Takes every button off the wall. */
    @Shadow
    public abstract void cleanup();

    /** Makes it put its buttons back at the next tick. */
    @Shadow
    public abstract void markDirty();

    @Inject(at = @At("HEAD"), method = "tick", cancellable = true)
    private void lockoutsabotage$makeRoom(CallbackInfo info) {
        if (BingoWall.tick()) {
            if (!lockoutsabotage$emptied) {
                lockoutsabotage$emptied = true;
                cleanup();
            }
            BingoWall.emptied();
            info.cancel();
        } else if (lockoutsabotage$emptied) {
            lockoutsabotage$emptied = false;
            markDirty();
        }
    }
}
