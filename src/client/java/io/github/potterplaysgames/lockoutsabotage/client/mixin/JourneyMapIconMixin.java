package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import io.github.potterplaysgames.lockoutsabotage.client.JourneyMapLink;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

/** Keeps the icons of disguised mobs moving. */
@Pseudo
@Mixin(targets = "journeymap.client.render.draw.DrawEntityStep", remap = false)
abstract class JourneyMapIconMixin {
    @Shadow
    WeakReference<LivingEntity> entityRef;

    @Inject(at = @At("HEAD"), method = "draw", require = 0)
    private void lockoutsabotage$move(CallbackInfo info) {
        JourneyMapLink.move(entityRef.get());
    }
}
