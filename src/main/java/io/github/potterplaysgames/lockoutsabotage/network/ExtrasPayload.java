package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server to client: what Handicap's lists have to know about the player's handicaps.
 *
 * @param ids    which of this mod's own handicaps the player has
 * @param secret which handicaps, from either mod, the player may not know the name of
 */
public record ExtrasPayload(List<String> ids, List<String> secret) implements CustomPacketPayload {
    public static final Type<ExtrasPayload> TYPE = new Type<>(LockoutSabotage.id("extras"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExtrasPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ExtrasPayload::ids,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ExtrasPayload::secret,
            ExtrasPayload::new);

    @Override
    public Type<ExtrasPayload> type() {
        return TYPE;
    }
}
