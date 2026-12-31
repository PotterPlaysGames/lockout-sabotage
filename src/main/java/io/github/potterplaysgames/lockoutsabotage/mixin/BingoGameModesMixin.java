package io.github.potterplaysgames.lockoutsabotage.mixin;

import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Makes Bingo's "Features" button half as wide, so our "Sabotage" button fits next to it. */
@Pseudo
@Mixin(targets = "me.jfenn.bingo.common.menu.GameModesKt", remap = false)
abstract class BingoGameModesMixin {
    /** The only button there that is not one of the four game modes. */
    @Unique
    private static final String FEATURES =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerTileButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;"
            + "Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;"
            + "Lme/jfenn/bingo/common/menu/Property;FLjava/util/List;Lme/jfenn/bingo/common/menu/Property;"
            + "Lme/jfenn/bingo/common/menu/Property;Ljava/lang/String;"
            + "Lme/jfenn/bingo/platform/IDisplayEntity$Brightness;DD"
            + "Lme/jfenn/bingo/platform/permission/IPermissionNode;Lkotlin/jvm/functions/Function1;"
            + "ILjava/lang/Object;)V";
    /** As wide as the game mode above it. */
    @Unique
    private static final double WIDTH = 1.2;

    @ModifyArg(at = @At(value = "INVOKE", target = FEATURES), method = "registerGameModes", index = 11)
    private static double lockoutsabotage$halfWidth(double width) {
        return WIDTH;
    }

    /** @param position the middle of its bottom edge */
    @ModifyArg(at = @At(value = "INVOKE", target = FEATURES), method = "registerGameModes", index = 1)
    private static Vector3d lockoutsabotage$toTheLeft(Vector3d position) {
        return position.sub(0.65, 0, 0, new Vector3d());
    }

    /** There is no room for the dots. */
    @ModifyArg(at = @At(value = "INVOKE", target = FEATURES), method = "registerGameModes", index = 2)
    private static String lockoutsabotage$noIcon(String icon) {
        return null;
    }
}
