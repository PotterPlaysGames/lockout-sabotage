package io.github.potterplaysgames.lockoutsabotage.client;

import io.github.potterplaysgames.lockoutsabotage.Setting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** A slider that moves in whole steps and reports the new value once, when it is let go. */
final class SettingSlider extends AbstractSliderButton {
    private final Setting setting;
    private final int[] steps;
    private final IntConsumer changed;
    private int current;
    private boolean held;

    SettingSlider(Setting setting, int[] steps, int width, int value, IntConsumer changed) {
        super(0, 0, width, 20, Component.empty(), 0);
        this.setting = setting;
        this.steps = steps;
        this.changed = changed;
        setTooltip(Tooltip.create(Component.translatable("lockoutsabotage.settings." + setting.id + ".tip")));
        show(value);
    }

    /** Shows what the server says, unless it is being dragged right now. */
    void show(int newValue) {
        if (held) {
            return;
        }
        current = newValue;
        value = (double) nearestStep(newValue) / (steps.length - 1);
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(CommonComponents.optionNameValue(setting.displayName(), setting.displayValue(current)));
    }

    /** Called while dragging. */
    @Override
    protected void applyValue() {
        int step = (int) Math.round(value * (steps.length - 1));
        value = (double) step / (steps.length - 1);
        current = steps[step];
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        held = true;
        super.onClick(event, doubleClick);
    }

    @Override
    public void onRelease(MouseButtonEvent event) {
        super.onRelease(event);
        held = false;
        changed.accept(current);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!canChangeValue || !event.isLeft() && !event.isRight()) {
            return super.keyPressed(event);
        }
        int step = Math.clamp(nearestStep(current) + (event.isLeft() ? -1 : 1), 0, steps.length - 1);
        if (steps[step] != current) {
            show(steps[step]);
            changed.accept(current);
        }
        return true;
    }

    private int nearestStep(int wanted) {
        int nearest = 0;
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == wanted) {
                return i;
            }
            // 0 stands for "no limit", so it is not close to any other number
            if (steps[i] != 0 && Math.abs(steps[i] - wanted) < Math.abs(steps[nearest] - wanted)) {
                nearest = i;
            }
        }
        return nearest;
    }
}
