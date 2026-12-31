package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import com.handicap.Handicap;
import com.handicap.client.InventoryPanel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.potterplaysgames.lockoutsabotage.client.ExtrasInLists;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hovering over a handicap in the inventory shows what it is, so secret ones have to be hidden there too. */
@Mixin(InventoryPanel.class)
abstract class InventoryPanelMixin {
    @WrapOperation(method = "tooltip", at = @At(value = "INVOKE",
            target = "Lcom/handicap/Handicap;displayName()Lnet/minecraft/network/chat/Component;"))
    private static Component lockoutsabotage$hideName(Handicap handicap, Operation<Component> original) {
        return ExtrasInLists.isSecret(handicap) ? Component.literal("???") : original.call(handicap);
    }

    @WrapOperation(method = "tooltip", at = @At(value = "INVOKE",
            target = "Lcom/handicap/Handicap;description()Lnet/minecraft/network/chat/Component;"))
    private static Component lockoutsabotage$hideDescription(Handicap handicap, Operation<Component> original) {
        return ExtrasInLists.isSecret(handicap) ? Component.translatable("lockoutsabotage.secret.desc")
                : original.call(handicap);
    }
}
