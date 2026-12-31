package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.network.ChangeSettingPayload;
import io.github.potterplaysgames.lockoutsabotage.network.ChoosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.ClosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.ExtrasPayload;
import io.github.potterplaysgames.lockoutsabotage.network.OfferPayload;
import io.github.potterplaysgames.lockoutsabotage.network.OpenSettingsPayload;
import io.github.potterplaysgames.lockoutsabotage.network.PanelTipPayload;
import io.github.potterplaysgames.lockoutsabotage.network.SettingsPayload;
import io.github.potterplaysgames.lockoutsabotage.network.TasksPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

public class LockoutSabotage implements ModInitializer {
    public static final String MOD_ID = "lockoutsabotage";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(OfferPayload.TYPE, OfferPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClosePayload.TYPE, ClosePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChoosePayload.TYPE, ChoosePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TasksPayload.TYPE, TasksPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PanelTipPayload.TYPE, PanelTipPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ExtrasPayload.TYPE, ExtrasPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(OpenSettingsPayload.TYPE, OpenSettingsPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChangeSettingPayload.TYPE, ChangeSettingPayload.CODEC);

        DistantHorizonsLink.register();
        new WorldId().register();

        SabotageMatch match = new SabotageMatch(
                SabotageConfig.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json")));
        match.register();

        // Fabric runs this on the server thread
        ServerPlayNetworking.registerGlobalReceiver(ChoosePayload.TYPE,
                (payload, context) -> match.choose(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(OpenSettingsPayload.TYPE,
                (payload, context) -> match.sendSettings(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(ChangeSettingPayload.TYPE,
                (payload, context) -> match.changeSetting(context.player(), payload));
        // This one can arrive on a network thread, so hand it over to the server thread
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID player = handler.player.getUUID();
            server.execute(() -> match.playerLeft(player));
        });
        ServerTickEvents.END_SERVER_TICK.register(match::tick);
        PlayerBlockBreakEvents.AFTER.register((level, breaker, pos, state, blockEntity) -> {
            if (breaker instanceof ServerPlayer player) {
                match.blockMined(player);
            }
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof ServerPlayer serverPlayer) {
                match.usedBlock(serverPlayer, hit.getBlockPos());
            }
            return InteractionResult.PASS; // only watching
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                match.playerDied(player);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            // Leaving the End also counts as a respawn, but alive
            if (!alive) {
                match.playerRespawned(player);
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(match::serverStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(match::serverStopping);
    }
}
