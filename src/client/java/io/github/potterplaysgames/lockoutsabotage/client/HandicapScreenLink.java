package io.github.potterplaysgames.lockoutsabotage.client;

import com.handicap.client.HandicapSettingsScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Puts a button for our settings on Handicap's settings screen. The only client class that touches Handicap. */
final class HandicapScreenLink {
    private static final int WIDTH = 150;
    private static final int GAP = 10;
    private static final Component TEXT = Component.translatable("lockoutsabotage.settings.open");

    private HandicapScreenLink() {
    }

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof HandicapSettingsScreen) {
                // Switching tabs there replaces every button, and no event says so, so look before each frame
                ScreenEvents.beforeExtract(screen).register((current, graphics) -> addButton(current));
            }
        });
    }

    private static void addButton(Screen screen) {
        List<AbstractWidget> widgets = Screens.getWidgets(screen);
        if (widgets.stream().anyMatch(widget -> widget.getMessage() == TEXT)) {
            return;
        }
        int left = screen.width / 2 - GAP / 2 - WIDTH;
        int y = screen.height - 24;
        // Handicap adds its Done button last. Share that row with it.
        if (!widgets.isEmpty()) {
            AbstractWidget done = widgets.getLast();
            y = done.getY();
            done.setX(screen.width / 2 + GAP / 2);
            done.setWidth(WIDTH);
        }
        widgets.add(Button.builder(TEXT, button ->
                        Minecraft.getInstance().gui.setScreen(new SettingsScreen(screen)))
                .bounds(left, y, WIDTH, 20)
                .build());
    }
}
