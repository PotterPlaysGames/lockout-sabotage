package io.github.potterplaysgames.lockoutsabotage.client;

import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Adds Sabotage to Bingo's button on the title screen and to the name of the world it makes. The only client
 * class that depends on how Bingo works. If Bingo changes either, this does nothing.
 */
final class BingoScreenLink {
    /**
     * Bingo starts its world names with this, and deletes finished worlds that have it, so it has to stay first.
     */
    private static final String BINGO_TAG = ChatFormatting.GREEN + "[BINGO]" + ChatFormatting.WHITE;
    private static final String OUR_TAG = ChatFormatting.RED + "[SABOTAGE]" + ChatFormatting.WHITE;

    /** The button is a picture. This is the label it has for the narrator. */
    private static final String BUTTON_LABEL = "BINGO!";
    private static final Component BADGE = Component.translatable("lockoutsabotage.title.badge")
            .withStyle(ChatFormatting.BOLD);
    private static final int BADGE_COLOR = 0xFFFF5555;
    private static final int BADGE_BACKGROUND = 0xFF2A0A0A;
    private static final float BADGE_TILT = (float) Math.toRadians(-6);

    private BingoScreenLink() {
    }

    static void register() {
        // Bingo adds its tag in the same event, so ours has to run in a later phase
        Identifier afterBingo = LockoutSabotage.id("after_bingo");
        ScreenEvents.BEFORE_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, afterBingo);
        ScreenEvents.BEFORE_INIT.register(afterBingo, (client, screen, width, height) -> {
            if (screen instanceof CreateWorldScreen createWorld) {
                tagWorldName(createWorld.getUiState());
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof TitleScreen) {
                ScreenEvents.afterForeground(screen).register(BingoScreenLink::drawBadge);
            }
        });
    }

    private static void tagWorldName(WorldCreationUiState world) {
        String name = world.getName();
        if (name.startsWith(BINGO_TAG) && !name.contains(OUR_TAG)) {
            world.setName(BINGO_TAG + OUR_TAG + name.substring(BINGO_TAG.length()));
        }
    }

    private static void drawBadge(Screen screen, GuiGraphicsExtractor graphics) {
        for (AbstractWidget widget : Screens.getWidgets(screen)) {
            if (widget.getMessage().getString().equals(BUTTON_LABEL)) {
                Font font = Screens.getFont(screen);
                int width = font.width(BADGE);
                graphics.pose().pushMatrix();
                graphics.pose().translate(widget.getX() + widget.getWidth() / 2F,
                        widget.getY() + widget.getHeight() - 5F);
                graphics.pose().rotate(BADGE_TILT);
                graphics.fill(-width / 2 - 3, -6, (width + 1) / 2 + 3, 6, BADGE_COLOR);
                graphics.fill(-width / 2 - 2, -5, (width + 1) / 2 + 2, 5, BADGE_BACKGROUND);
                graphics.text(font, BADGE, -width / 2, -4, BADGE_COLOR);
                graphics.pose().popMatrix();
            }
        }
    }
}
