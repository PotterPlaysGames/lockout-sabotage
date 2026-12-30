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
 * Server to client: every setting, for the settings screen. Values are in the order of the Setting enum.
 *
 * @param stacking     whether Handicap lets players have more than one
 * @param inventory    whether Bingo's Inventory mode is on
 * @param replaceGoals whether Bingo's Replace Goals is on
 */
public record SettingsPayload(boolean canEdit, boolean stacking, boolean inventory, boolean replaceGoals,
                              List<Integer> values, List<Choice> handicaps)
        implements CustomPacketPayload {
    /**
     * @param offered     whether our settings let it be picked
     * @param unavailable whether it is turned off in Handicap's own settings, which overrides ours
     */
    public record Choice(String id, Component name, Component description, boolean offered, boolean unavailable) {
        static final StreamCodec<RegistryFriendlyByteBuf, Choice> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Choice::id,
                ComponentSerialization.STREAM_CODEC, Choice::name,
                ComponentSerialization.STREAM_CODEC, Choice::description,
                ByteBufCodecs.BOOL, Choice::offered,
                ByteBufCodecs.BOOL, Choice::unavailable,
                Choice::new);
    }

    public static final Type<SettingsPayload> TYPE = new Type<>(LockoutSabotage.id("settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SettingsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SettingsPayload::canEdit,
            ByteBufCodecs.BOOL, SettingsPayload::stacking,
            ByteBufCodecs.BOOL, SettingsPayload::inventory,
            ByteBufCodecs.BOOL, SettingsPayload::replaceGoals,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), SettingsPayload::values,
            Choice.CODEC.apply(ByteBufCodecs.list()), SettingsPayload::handicaps,
            SettingsPayload::new);

    @Override
    public Type<SettingsPayload> type() {
        return TYPE;
    }
}
