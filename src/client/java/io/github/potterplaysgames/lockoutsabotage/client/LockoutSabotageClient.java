package io.github.potterplaysgames.lockoutsabotage.client;

import io.github.potterplaysgames.lockoutsabotage.DistantHorizonsLink;
import io.github.potterplaysgames.lockoutsabotage.HandicapLink;
import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import io.github.potterplaysgames.lockoutsabotage.network.ClosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.ExtrasPayload;
import io.github.potterplaysgames.lockoutsabotage.network.ModesPayload;
import io.github.potterplaysgames.lockoutsabotage.network.OfferPayload;
import io.github.potterplaysgames.lockoutsabotage.network.PanelTipPayload;
import io.github.potterplaysgames.lockoutsabotage.network.SettingsPayload;
import io.github.potterplaysgames.lockoutsabotage.network.TasksPayload;
import io.github.potterplaysgames.lockoutsabotage.network.WorldIdPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

import java.util.List;

public class LockoutSabotageClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HandicapLink.moveListOffScoreboard();
        HandicapScreenLink.register();
        BingoScreenLink.register();
        ClientPlayNetworking.registerGlobalReceiver(ModesPayload.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof SettingsScreen screen) {
                screen.show(payload.modes());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (settings, context) -> {
            if (context.client().gui.screen() instanceof SettingsScreen screen) {
                screen.show(settings);
            }
        });
        ClientConfigurationConnectionEvents.INIT.register((handler, client) -> {
            // The host's own game shares this with the server, which has set it already
            if (!client.hasSingleplayerServer()) {
                DistantHorizonsLink.setWorldId(null);
            }
            JourneyMapLink.setWorldId(null);
        });
        ClientConfigurationNetworking.registerGlobalReceiver(WorldIdPayload.TYPE,
                (payload, context) -> worldIdReceived(payload));
        ClientPlayNetworking.registerGlobalReceiver(WorldIdPayload.TYPE,
                (payload, context) -> worldIdReceived(payload));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> JourneyMapLink.levelChanged());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> JourneyMapLink.levelChanged());
        PickPanel panel = new PickPanel();
        ClientPlayNetworking.registerGlobalReceiver(OfferPayload.TYPE, (offer, context) -> panel.show(offer));
        ClientPlayNetworking.registerGlobalReceiver(ClosePayload.TYPE, (close, context) -> panel.hide());
        ClientPlayNetworking.registerGlobalReceiver(TasksPayload.TYPE, (tasks, context) -> panel.showTasks(tasks.lines()));
        ClientPlayNetworking.registerGlobalReceiver(ExtrasPayload.TYPE, (extras, context) -> ExtrasInLists.show(extras));
        PanelTip tip = new PanelTip();
        ClientPlayNetworking.registerGlobalReceiver(PanelTipPayload.TYPE, (payload, context) -> tip.show(payload.lines()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            panel.clear();
            tip.show(List.of());
            ExtrasInLists.show(new ExtrasPayload(List.of(), List.of()));
        }));
        HudElementRegistry.addLast(LockoutSabotage.id("panel_tip"), tip);
        ClientTickEvents.END_CLIENT_TICK.register(panel::tick);
        // Added last so it draws over other overlays
        HudElementRegistry.addLast(LockoutSabotage.id("pick_panel"), panel);
    }

    private static void worldIdReceived(WorldIdPayload payload) {
        DistantHorizonsLink.setWorldId(payload.id());
        // In an ordinary world, the player may have a map already
        JourneyMapLink.setWorldId(payload.temporary() ? payload.id() : null);
    }
}
