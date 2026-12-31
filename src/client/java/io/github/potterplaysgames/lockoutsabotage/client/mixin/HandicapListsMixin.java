package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import com.handicap.Handicap;
import com.handicap.client.HandicapHud;
import com.handicap.client.InventoryPanel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.potterplaysgames.lockoutsabotage.client.ExtrasInLists;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Handicap's lists go through every handicap and keep the ones the player has. This adds ours to both steps, and
 * hides the names of secret ones.
 */
@Mixin({HandicapHud.class, InventoryPanel.class})
abstract class HandicapListsMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/handicap/Handicap;values()[Lcom/handicap/Handicap;"))
    private static Handicap[] lockoutsabotage$addOurs(Handicap[] original) {
        return ExtrasInLists.addTo(original);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/handicap/client/ClientState;has(Lcom/handicap/Handicap;)Z"))
    private static boolean lockoutsabotage$hasOurs(Handicap handicap, Operation<Boolean> original) {
        return ExtrasInLists.isStandIn(handicap) || original.call(handicap);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/handicap/Handicap;displayName()Lnet/minecraft/network/chat/Component;"))
    private static Component lockoutsabotage$hideName(Handicap handicap, Operation<Component> original) {
        return ExtrasInLists.isSecret(handicap) ? Component.literal("???") : original.call(handicap);
    }
}
