package io.github.potterplaysgames.lockoutsabotage.mixin;

import io.github.potterplaysgames.lockoutsabotage.DistantHorizonsLink;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bingo closes the old worlds itself when it makes new ones, so Fabric's unload event does not happen. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(at = @At("HEAD"), method = "close")
    private void lockoutsabotage$closed(CallbackInfo info) {
        ServerLevel level = (ServerLevel) (Object) this;
        // When the game stops, the event does happen
        if (level.getServer().isRunning()) {
            DistantHorizonsLink.worldClosed(level);
        }
    }
}
