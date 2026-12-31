package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: tells this world apart from earlier ones on the same server. Sent before the player joins, and
 * again when Bingo makes a new world. Distant Horizons and JourneyMap use it to keep the worlds apart.
 *
 * @param temporary whether Bingo replaces this world after a round. False for an ordinary world.
 */
public record WorldIdPayload(String id, boolean temporary) implements CustomPacketPayload {
    public static final Type<WorldIdPayload> TYPE = new Type<>(LockoutSabotage.id("world_id"));
    public static final StreamCodec<FriendlyByteBuf, WorldIdPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, WorldIdPayload::id, ByteBufCodecs.BOOL, WorldIdPayload::temporary, WorldIdPayload::new);

    @Override
    public Type<WorldIdPayload> type() {
        return TYPE;
    }
}
