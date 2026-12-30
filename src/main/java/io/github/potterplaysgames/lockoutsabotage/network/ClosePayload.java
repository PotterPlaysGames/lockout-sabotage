package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: hide the panel. */
public record ClosePayload() implements CustomPacketPayload {
    public static final ClosePayload INSTANCE = new ClosePayload();
    public static final Type<ClosePayload> TYPE = new Type<>(LockoutSabotage.id("close"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClosePayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<ClosePayload> type() {
        return TYPE;
    }
}
