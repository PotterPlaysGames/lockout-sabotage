package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the settings screen was opened, so send the settings. */
public record OpenSettingsPayload() implements CustomPacketPayload {
    public static final OpenSettingsPayload INSTANCE = new OpenSettingsPayload();
    public static final Type<OpenSettingsPayload> TYPE = new Type<>(LockoutSabotage.id("open_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenSettingsPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<OpenSettingsPayload> type() {
        return TYPE;
    }
}
