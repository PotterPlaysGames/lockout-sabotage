package io.github.potterplaysgames.lockoutsabotage.network;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: change one setting. The server checks who is asking and whether the value is allowed.
 *
 * @param key   a setting's id, a handicap's id (1 to offer it, 0 to never offer it), or {@link #RESET}
 */
public record ChangeSettingPayload(String key, int value) implements CustomPacketPayload {
    public static final String RESET = "reset";
    public static final Type<ChangeSettingPayload> TYPE = new Type<>(LockoutSabotage.id("change_setting"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChangeSettingPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), ChangeSettingPayload::key,
            ByteBufCodecs.VAR_INT, ChangeSettingPayload::value,
            ChangeSettingPayload::new);

    @Override
    public Type<ChangeSettingPayload> type() {
        return TYPE;
    }
}
