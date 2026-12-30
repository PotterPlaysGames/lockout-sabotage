package io.github.potterplaysgames.lockoutsabotage.client;

import io.github.potterplaysgames.lockoutsabotage.HandicapLink;
import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import io.github.potterplaysgames.lockoutsabotage.network.ClosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.OfferPayload;
import io.github.potterplaysgames.lockoutsabotage.network.PanelTipPayload;
import io.github.potterplaysgames.lockoutsabotage.network.SettingsPayload;
import io.github.potterplaysgames.lockoutsabotage.network.TasksPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (settings, context) -> {
            if (context.client().gui.screen() instanceof SettingsScreen screen) {
                screen.show(settings);
            }
        });
        PickPanel panel = new PickPanel();
        ClientPlayNetworking.registerGlobalReceiver(OfferPayload.TYPE, (offer, context) -> panel.show(offer));
        ClientPlayNetworking.registerGlobalReceiver(ClosePayload.TYPE, (close, context) -> panel.hide());
        ClientPlayNetworking.registerGlobalReceiver(TasksPayload.TYPE, (tasks, context) -> panel.showTasks(tasks.lines()));
        PanelTip tip = new PanelTip();
        ClientPlayNetworking.registerGlobalReceiver(PanelTipPayload.TYPE, (payload, context) -> tip.show(payload.lines()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            panel.clear();
            tip.show(List.of());
        }));
        HudElementRegistry.addLast(LockoutSabotage.id("panel_tip"), tip);
        ClientTickEvents.END_CLIENT_TICK.register(panel::tick);
        // Added last so it draws over other overlays
        HudElementRegistry.addLast(LockoutSabotage.id("pick_panel"), panel);
    }
}
