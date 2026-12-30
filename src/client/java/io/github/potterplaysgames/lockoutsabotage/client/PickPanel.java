package io.github.potterplaysgames.lockoutsabotage.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.potterplaysgames.lockoutsabotage.LockoutSabotage;
import io.github.potterplaysgames.lockoutsabotage.network.ChoosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.OfferPayload;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** The overlay with the choices and the tasks, and the keys that pick a choice. It never takes the mouse or keyboard. */
final class PickPanel implements HudElement {
    private static final int PADDING = 6;
    private static final int LINE = 10;
    private static final int ROW = 2 * LINE + 4;
    private static final int BACKGROUND = 0xE0101010;
    private static final int TASKS_BACKGROUND = 0xA0101010;
    private static final int GREEN = 0xFF55FF55;
    private static final int BORDER = 0xFFFF5555;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int YELLOW = 0xFFFFFF55;

    private final List<KeyMapping> keys;
    private OfferPayload offer;
    private int ticksLeft;
    private boolean picked;
    private List<Component> tasks = List.of();

    PickPanel() {
        KeyMapping.Category category = KeyMapping.Category.register(LockoutSabotage.id("picks"));
        keys = List.of(
                key("pick_1", InputConstants.KEY_Z, category),
                key("pick_2", InputConstants.KEY_X, category),
                key("pick_3", InputConstants.KEY_C, category),
                // Only needed for the cure, which comes on top of the normal choices
                key("pick_4", InputConstants.KEY_V, category));
    }

    private static KeyMapping key(String name, int defaultKey, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.lockoutsabotage." + name, defaultKey, category));
    }

    void show(OfferPayload newOffer) {
        boolean isNew = offer == null || offer.offerId() != newOffer.offerId();
        offer = newOffer;
        ticksLeft = newOffer.ticksLeft();
        if (isNew) {
            picked = false;
            forgetKeyPresses();
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(
                            BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_LEVELUP), 1.5F, 1));
        }
    }

    void hide() {
        offer = null;
    }

    void showTasks(List<Component> lines) {
        tasks = lines;
    }

    void clear() {
        hide();
        tasks = List.of();
    }

    void tick(Minecraft client) {
        if (offer == null) {
            forgetKeyPresses();
            return;
        }
        if (ticksLeft > 0 && !client.isPaused()) {
            ticksLeft--;
        }
        for (int i = 0; i < keys.size(); i++) {
            while (keys.get(i).consumeClick()) {
                if (!picked && i < offer.options().size()) {
                    picked = true; // the server answers by closing the panel or sending the next offer
                    ClientPlayNetworking.send(new ChoosePayload(offer.offerId(), i));
                }
            }
        }
    }

    /** Stops a press from before the panel opened from picking something. */
    private void forgetKeyPresses() {
        for (KeyMapping key : keys) {
            while (key.consumeClick()) {
                // discard
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Font font = Minecraft.getInstance().font;
        int bottom = offer == null || picked ? 0 : drawOffer(graphics, font);
        if (!tasks.isEmpty()) {
            drawTasks(graphics, font, bottom + 4);
        }
    }

    private void drawTasks(GuiGraphicsExtractor graphics, Font font, int top) {
        Component title = Component.translatable("lockoutsabotage.work.title").withStyle(ChatFormatting.BOLD);
        int inner = Math.max(font.width(title), tasks.stream().mapToInt(font::width).max().orElse(0));
        int left = (graphics.guiWidth() - inner) / 2 - PADDING;
        graphics.fill(left, top, left + inner + 2 * PADDING, top + (tasks.size() + 1) * LINE + PADDING, TASKS_BACKGROUND);
        int y = top + PADDING / 2 + 1;
        graphics.text(font, title, left + PADDING, y, GREEN);
        for (Component task : tasks) {
            y += LINE;
            graphics.text(font, task, left + PADDING, y, WHITE);
        }
    }

    /** @return where it ends */
    private int drawOffer(GuiGraphicsExtractor graphics, Font font) {
        List<OfferPayload.Option> options = offer.options();
        Component title = offer.title().copy().withStyle(ChatFormatting.BOLD);
        String seconds = (ticksLeft + 19) / 20 + "s";

        int keyWidth = 0;
        int textWidth = 0;
        for (int i = 0; i < options.size(); i++) {
            keyWidth = Math.max(keyWidth, font.width(keyLabel(i)));
            textWidth = Math.max(textWidth, Math.max(
                    font.width(options.get(i).name()), font.width(options.get(i).description())));
        }
        keyWidth += PADDING;
        // Long descriptions wrap onto a second line instead of running off a small screen
        int maxText = Math.max(80, graphics.guiWidth() / 2 - keyWidth - 2 * PADDING);
        textWidth = Math.min(textWidth, maxText);
        int inner = Math.max(keyWidth + textWidth, font.width(title) + PADDING + font.width(seconds));

        int height = 2 * PADDING + LINE + 6;
        for (OfferPayload.Option option : options) {
            height += rowHeight(font, option, inner - keyWidth);
        }
        if (offer.queuedBehind() > 0) {
            height += LINE;
        }

        // Top middle: the bingo card and its messages are on the left, the scoreboard on the right
        int width = inner + 2 * PADDING;
        int left = (graphics.guiWidth() - width) / 2;
        int top = 4;
        int right = left + width;
        graphics.fill(left, top, right, top + height, BACKGROUND);
        graphics.outline(left, top, right - left, height, BORDER);

        int x = left + PADDING;
        int y = top + PADDING;
        graphics.text(font, title, x, y, BORDER);
        graphics.text(font, seconds, right - PADDING - font.width(seconds), y, WHITE);
        y += LINE;
        int barWidth = inner * ticksLeft / Math.max(1, offer.ticksTotal());
        graphics.fill(x, y, x + barWidth, y + 2, BORDER);
        y += 6;

        for (int i = 0; i < options.size(); i++) {
            OfferPayload.Option option = options.get(i);
            graphics.text(font, keyLabel(i), x, y, YELLOW);
            graphics.text(font, option.name(), x + keyWidth, y, WHITE);
            graphics.textWithWordWrap(font, option.description(), x + keyWidth, y + LINE, inner - keyWidth, GRAY);
            y += rowHeight(font, option, inner - keyWidth);
        }
        if (offer.queuedBehind() > 0) {
            graphics.text(font, Component.translatable("lockoutsabotage.panel.queued", offer.queuedBehind()), x, y, GRAY);
        }
        return top + height;
    }

    private Component keyLabel(int option) {
        return Component.literal("[").append(keys.get(option).getTranslatedKeyMessage()).append("]");
    }

    private static int rowHeight(Font font, OfferPayload.Option option, int width) {
        return ROW + (font.split(option.description(), width).size() - 1) * font.lineHeight;
    }
}
