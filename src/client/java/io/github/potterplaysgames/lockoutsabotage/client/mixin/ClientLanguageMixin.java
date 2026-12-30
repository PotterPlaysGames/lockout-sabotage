package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.HashMap;
import java.util.Map;

/**
 * Adds a sentence about sabotages to some of Bingo's own descriptions. A language file cannot do this, because
 * Minecraft reads those of different mods in no particular order, and it would replace Bingo's text.
 */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
    /** In our language file, this comes before the name of the text to add to. */
    private static final String PREFIX = "lockoutsabotage.added_to.";

    @ModifyArg(method = "loadFrom", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
    private static Map<String, String> lockoutsabotage$addToBingo(Map<String, String> texts) {
        Map<String, String> changed = new HashMap<>(texts);
        texts.forEach((key, text) -> {
            if (key.startsWith(PREFIX)) {
                changed.computeIfPresent(key.substring(PREFIX.length()), (name, original) -> original + "\n" + text);
            }
        });
        return changed;
    }
}
