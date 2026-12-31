package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: tells this world apart from earlier ones on the same server. Sent before the player joins, and
 * again when Bingo makes a new world. See {@link io.github.potterplaysgames.lockoutsabotage.DistantHorizonsLink}.
 */
public record WorldIdPayload(String id) implements CustomPacketPayload {
    public static final Type<WorldIdPayload> TYPE = new Type<>(LockoutSabotage.id("world_id"));
    public static final StreamCodec<FriendlyByteBuf, WorldIdPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, WorldIdPayload::id, WorldIdPayload::new);

    @Override
    public Type<WorldIdPayload> type() {
        return TYPE;
    }
}
