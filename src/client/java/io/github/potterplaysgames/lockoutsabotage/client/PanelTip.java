package io.github.potterplaysgames.lockoutsabotage.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Describes the button of our lobby menu that the player is looking at, below the crosshair like Bingo does. */
final class PanelTip implements HudElement {
    private static final int WRAP = 200;
    private static final int LINE = 10;
    private static final int PADDING = 4;
    private static final int BELOW_CROSSHAIR = 26;
    private static final int BACKGROUND = 0xF0100010;
    private static final int BORDER = 0xFFFF5555;
    private static final int TITLE = 0xFFFF9999;
    private static final int WHITE = 0xFFFFFFFF;

    private List<Component> lines = List.of();

    void show(List<Component> newLines) {
        lines = newLines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (lines.isEmpty() || Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        lines.forEach(line -> wrapped.addAll(font.split(line, WRAP)));
        int width = wrapped.stream().mapToInt(font::width).max().orElse(0) + 2 * PADDING;
        int height = wrapped.size() * LINE + 2 * PADDING - 2;
        int left = (graphics.guiWidth() - width) / 2;
        int top = Math.max(0, Math.min(graphics.guiHeight() / 2 + BELOW_CROSSHAIR, graphics.guiHeight() - height));
        graphics.fill(left, top, left + width, top + height, BACKGROUND);
        graphics.outline(left, top, width, height, BORDER);
        for (int i = 0; i < wrapped.size(); i++) {
            graphics.text(font, wrapped.get(i), left + PADDING, top + PADDING + i * LINE, i == 0 ? TITLE : WHITE);
        }
    }
}
