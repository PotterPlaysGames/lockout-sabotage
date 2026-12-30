package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server to client: what the setting on the lobby panel that the player is looking at does.
 *
 * @param lines the name and the description, or nothing to hide it
 */
public record PanelTipPayload(List<Component> lines) implements CustomPacketPayload {
    public static final Type<PanelTipPayload> TYPE = new Type<>(LockoutSabotage.id("panel_tip"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PanelTipPayload> CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), PanelTipPayload::lines,
            PanelTipPayload::new);

    @Override
    public Type<PanelTipPayload> type() {
        return TYPE;
    }
}
