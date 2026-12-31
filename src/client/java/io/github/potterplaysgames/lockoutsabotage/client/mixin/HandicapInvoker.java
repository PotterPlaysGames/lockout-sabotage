package io.github.potterplaysgames.lockoutsabotage.client.mixin;

import com.handicap.Handicap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Java does not allow making new enum values, but this does. See ExtrasInLists for why. */
@Mixin(Handicap.class)
public interface HandicapInvoker {
    @Invoker("<init>")
    static Handicap create(String name, int ordinal, String id) {
        throw new AssertionError(); // replaced by the mixin
    }
}
