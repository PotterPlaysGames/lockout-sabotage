package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import io.github.potterplaysgames.lockoutsabotage.client.JourneyMapLink;
import com.mojang.authlib.GameProfile;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides the faces of players during Prosopagnosia. */
@Pseudo
@Mixin(targets = "journeymap.client.ui.minimap.EntityDisplay", remap = false)
abstract class JourneyMapFaceMixin {
    @Inject(at = @At("HEAD"), method = "getEntityTexture(Ljourneymap/client/ui/minimap/EntityDisplay;"
            + "Lcom/mojang/authlib/GameProfile;)Lnet/minecraft/resources/Identifier;", cancellable = true, require = 0)
    private static void lockoutsabotage$hideFace(@Coerce Enum<?> display, GameProfile profile,
                                                 CallbackInfoReturnable<Identifier> info) {
        Identifier face = display.name().equals("Dots") ? null : JourneyMapLink.hiddenFace(profile.id());
        if (face != null) {
            info.setReturnValue(face);
        }
    }
}
