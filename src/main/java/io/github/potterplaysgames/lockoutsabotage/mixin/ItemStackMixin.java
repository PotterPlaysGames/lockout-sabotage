package io.github.potterplaysgames.lockoutsabotage.mixin;

import io.github.potterplaysgames.lockoutsabotage.HandicapHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/** For Cheap Tools. Changes how much durability an item loses, before Minecraft takes it off. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyVariable(at = @At("HEAD"), argsOnly = true, method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V")
    private int lockoutsabotage$wearFaster(int amount, int sameAmount, ServerLevel level, ServerPlayer player,
                                           Consumer<ItemStack> onBreak) {
        return HandicapHooks.wear((ItemStack) (Object) this, player, amount);
    }
}
