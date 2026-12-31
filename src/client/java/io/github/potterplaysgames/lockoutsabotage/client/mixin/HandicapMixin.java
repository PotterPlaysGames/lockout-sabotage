package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import com.handicap.Handicap;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.potterplaysgames.lockoutsabotage.client.ExtrasInLists;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gives the stand-ins from ExtrasInLists our own texts. */
@Mixin(Handicap.class)
abstract class HandicapMixin {
    @ModifyReturnValue(at = @At("RETURN"), method = "displayName")
    private Component lockoutsabotage$name(Component original) {
        return lockoutsabotage$text(original, ".name");
    }

    @ModifyReturnValue(at = @At("RETURN"), method = "description")
    private Component lockoutsabotage$description(Component original) {
        return lockoutsabotage$text(original, ".desc");
    }

    private Component lockoutsabotage$text(Component original, String suffix) {
        Handicap self = (Handicap) (Object) this;
        return ExtrasInLists.isStandIn(self) ? Component.translatable(self.id + suffix) : original;
    }
}
