package io.github.potterplaysgames.lockoutsabotage.mixin;

import io.github.potterplaysgames.lockoutsabotage.HandicapHooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft counts everything players craft, eat and kill, so listening to the counting covers all of it. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(at = @At("TAIL"), method = "awardStat(Lnet/minecraft/stats/Stat;I)V")
    private void lockoutsabotage$statAwarded(Stat<?> stat, int amount, CallbackInfo info) {
        HandicapHooks.statAwarded((ServerPlayer) (Object) this, stat);
    }
}
