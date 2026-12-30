package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: show this choice. Sent again with the same id when the queue behind it grows. */
public record OfferPayload(int offerId, int ticksLeft, int ticksTotal, int queuedBehind, Component title,
                           List<Option> options) implements CustomPacketPayload {
    public record Option(Component name, Component description) {
        static final StreamCodec<RegistryFriendlyByteBuf, Option> CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Option::name,
                ComponentSerialization.STREAM_CODEC, Option::description,
                Option::new);
    }

    public static final Type<OfferPayload> TYPE = new Type<>(LockoutSabotage.id("offer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OfferPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OfferPayload::offerId,
            ByteBufCodecs.VAR_INT, OfferPayload::ticksLeft,
            ByteBufCodecs.VAR_INT, OfferPayload::ticksTotal,
            ByteBufCodecs.VAR_INT, OfferPayload::queuedBehind,
            ComponentSerialization.STREAM_CODEC, OfferPayload::title,
            Option.CODEC.apply(ByteBufCodecs.list()), OfferPayload::options,
            OfferPayload::new);

    @Override
    public Type<OfferPayload> type() {
        return TYPE;
    }
}
