package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.BingoModes;
import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: Bingo's modes, for the settings screen. Comes right before {@link SettingsPayload}. It is not a
 * part of that one, because players with an older version could not read it then.
 */
public record ModesPayload(BingoModes modes) implements CustomPacketPayload {
    public static final Type<ModesPayload> TYPE = new Type<>(LockoutSabotage.id("modes"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ModesPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, payload -> payload.modes().lockout(),
            ByteBufCodecs.BOOL, payload -> payload.modes().hiddenItems(),
            ByteBufCodecs.BOOL, payload -> payload.modes().consumeItems(),
            ByteBufCodecs.BOOL, payload -> payload.modes().alone(),
            (lockout, hiddenItems, consumeItems, alone) ->
                    new ModesPayload(new BingoModes(lockout, hiddenItems, consumeItems, alone)));

    @Override
    public Type<ModesPayload> type() {
        return TYPE;
    }
}
