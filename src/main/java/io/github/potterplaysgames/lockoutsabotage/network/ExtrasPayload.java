package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: which of this mod's own handicaps the player has, by id, for Handicap's lists. */
public record ExtrasPayload(List<String> ids) implements CustomPacketPayload {
    public static final Type<ExtrasPayload> TYPE = new Type<>(LockoutSabotage.id("extras"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExtrasPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ExtrasPayload::ids,
            ExtrasPayload::new);

    @Override
    public Type<ExtrasPayload> type() {
        return TYPE;
    }
}
