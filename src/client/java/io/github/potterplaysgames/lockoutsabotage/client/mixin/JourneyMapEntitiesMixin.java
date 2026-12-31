package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import io.github.potterplaysgames.lockoutsabotage.client.JourneyMapLink;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Hides what mobs really are during Prosopagnosia, by giving JourneyMap their disguises. */
@Pseudo
@Mixin(targets = "journeymap.client.model.entity.EntityHelper", remap = false)
abstract class JourneyMapEntitiesMixin {
    @ModifyArg(method = "getEntitiesNearby", require = 0, at = @At(value = "INVOKE",
            target = "Ljourneymap/client/data/DataCache;getEntityDTO(Lnet/minecraft/world/entity/LivingEntity;)"
                    + "Ljourneymap/client/model/entity/EntityDTO;"))
    private static LivingEntity lockoutsabotage$entry(LivingEntity entity) {
        return JourneyMapLink.shown(entity);
    }

    @ModifyArg(method = "getEntitiesNearby", require = 0, index = 0, at = @At(value = "INVOKE",
            target = "Ljourneymap/client/model/entity/EntityDTO;update(Lnet/minecraft/world/entity/LivingEntity;Z)V"))
    private static LivingEntity lockoutsabotage$details(LivingEntity entity) {
        return JourneyMapLink.shown(entity);
    }
}
