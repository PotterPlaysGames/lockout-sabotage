package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the option that was picked, counting from 0. The server checks both numbers. */
public record ChoosePayload(int offerId, int option) implements CustomPacketPayload {
    public static final Type<ChoosePayload> TYPE = new Type<>(LockoutSabotage.id("choose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChoosePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChoosePayload::offerId,
            ByteBufCodecs.VAR_INT, ChoosePayload::option,
            ChoosePayload::new);

    @Override
    public Type<ChoosePayload> type() {
        return TYPE;
    }
}
