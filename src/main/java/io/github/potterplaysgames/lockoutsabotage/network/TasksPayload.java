package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: the tasks that work off this player's handicaps, one line each. Empty hides the list. */
public record TasksPayload(List<Component> lines) implements CustomPacketPayload {
    public static final Type<TasksPayload> TYPE = new Type<>(LockoutSabotage.id("tasks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TasksPayload> CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), TasksPayload::lines,
            TasksPayload::new);

    @Override
    public Type<TasksPayload> type() {
        return TYPE;
    }
}
