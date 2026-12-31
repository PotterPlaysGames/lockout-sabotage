package io.github.potterplaysgames.lockoutsabotage.client;

import io.github.potterplaysgames.lockoutsabotage.BingoModes;
import io.github.potterplaysgames.lockoutsabotage.Escape;
import io.github.potterplaysgames.lockoutsabotage.Setting;
import io.github.potterplaysgames.lockoutsabotage.network.ChangeSettingPayload;
import io.github.potterplaysgames.lockoutsabotage.network.OpenSettingsPayload;
import io.github.potterplaysgames.lockoutsabotage.network.SettingsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * This mod's settings. The server holds the real ones: this asks for them, sends each change, and shows
 * whatever the server answers.
 */
final class SettingsScreen extends Screen {
    private static final int WIDGET_WIDTH = 150;
    private static final int GAP = 10;
    private static final int ROW_HEIGHT = 24;
    private static final int TOP = 40;
    private static final int BOTTOM = 32;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;

    private static final Component ON = CommonComponents.OPTION_ON.copy().withStyle(ChatFormatting.GREEN);
    private static final Component OFF = CommonComponents.OPTION_OFF.copy().withStyle(ChatFormatting.RED);

    private final Screen parent;
    /** What each widget needs to do when the server sends new settings. */
    private final List<Runnable> refreshers = new ArrayList<>();
    private SettingsPayload settings;
    private BingoModes modes = BingoModes.ONLY_LOCKOUT;
    private Rows rows;
    private Button reset;
    private boolean sureAboutReset;

    SettingsScreen(Screen parent) {
        super(Component.translatable("lockoutsabotage.settings.title"));
        this.parent = parent;
        if (serverHasMod()) {
            ClientPlayNetworking.send(OpenSettingsPayload.INSTANCE);
        }
    }

    private static boolean serverHasMod() {
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(OpenSettingsPayload.TYPE);
    }

    /** Comes before the settings, unless the server has an older version. */
    void show(BingoModes newModes) {
        modes = newModes;
    }

    /** New settings from the server. */
    void show(SettingsPayload newSettings) {
        boolean first = settings == null;
        settings = newSettings;
        if (first) {
            rebuildWidgets();
        } else {
            // Updates the widgets in place, which keeps the scroll position
            refreshers.forEach(Runnable::run);
        }
    }

    @Override
    protected void init() {
        refreshers.clear();
        sureAboutReset = false;
        double scrolled = rows == null ? 0 : rows.scrollAmount();
        rows = null;
        if (settings != null) {
            rows = addRenderableWidget(new Rows());
            addSettings();
            addHandicaps();
            rows.setScrollAmount(scrolled);
            reset = addRenderableWidget(Button.builder(Component.empty(), button -> resetClicked())
                    .bounds(width / 2 - GAP / 2 - WIDGET_WIDTH, height - 26, WIDGET_WIDTH, 20)
                    .tooltip(tip("reset"))
                    .build());
            refreshers.add(() -> {
                reset.active = settings.canEdit();
                reset.setMessage(text(sureAboutReset ? "reset.sure" : "reset"));
            });
        }
        int doneX = settings == null ? (width - WIDGET_WIDTH) / 2 : width / 2 + GAP / 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(doneX, height - 26, WIDGET_WIDTH, 20)
                .build());
        refreshers.forEach(Runnable::run);
    }

    private void addSettings() {
        rows.addPair(cycle(Setting.SABOTAGES), null);
        // "No limit" is stored as 0, but belongs after the highest number
        int[] limits = IntStream.concat(IntStream.rangeClosed(1, Setting.MAX_SABOTAGES.max), IntStream.of(0)).toArray();
        rows.addPair(slider(Setting.GOALS_PER_SABOTAGE, steps(Setting.GOALS_PER_SABOTAGE, 1)),
                slider(Setting.MAX_SABOTAGES, limits));
        rows.addPair(slider(Setting.SECONDS_TO_CHOOSE, steps(Setting.SECONDS_TO_CHOOSE, 5)),
                slider(Setting.CHOICES, steps(Setting.CHOICES, 1)));

        rows.addPair(cycle(Setting.TARGET), toggle(Setting.AVOID_CLASHES));
        rows.addPair(slider(Setting.HIDDEN_SQUARE_CHANCE, steps(Setting.HIDDEN_SQUARE_CHANCE, 10)),
                toggle(Setting.MYSTERY_BOX));
        rows.addPair(cycle(Setting.ESCAPE), cycle(Setting.WORK_DIFFICULTY));

        rows.addHeading(text("bingo_modes"));
        rows.addPair(toggle(Setting.STEALING), toggle(Setting.HIDDEN_SQUARE_RETURNS));
        rows.addPair(toggle(Setting.LINE_BONUS), toggle(Setting.SECRET_HANDICAPS));
        rows.addPair(toggle(Setting.SINGLE_USE), null);
    }

    /** For settings where only one of the options can be on. */
    private CycleButton<Integer> cycle(Setting setting) {
        CycleButton<Integer> button = CycleButton.builder(
                        (Integer value) -> text(setting.id + "." + value), value(setting))
                .withValues(IntStream.rangeClosed(setting.min, setting.max).boxed().toList())
                .create(0, 0, WIDGET_WIDTH, 20, text(setting.id), (clicked, value) -> send(setting.id, value));
        refreshers.add(() -> {
            button.setValue(value(setting));
            button.setTooltip(tip(setting.id)); // setting the value removes it
            button.active = settings.canEdit();
            button.setVisible(setting.isUseful(situation()));
        });
        return button;
    }

    private CycleButton<Boolean> toggle(Setting setting) {
        CycleButton<Boolean> toggle = CycleButton.booleanBuilder(ON, OFF, value(setting) == 1)
                .create(0, 0, WIDGET_WIDTH, 20, text(setting.id), (button, on) -> send(setting.id, on ? 1 : 0));
        refreshers.add(() -> {
            // Shows as off while another setting makes it do nothing, but the server remembers its value
            boolean useful = setting.isUseful(situation());
            toggle.setValue(useful && value(setting) == 1);
            toggle.active = useful && settings.canEdit();
            toggle.setTooltip(tip(useful ? setting.id : setting.id + ".blocked"));
        });
        return toggle;
    }

    private void addHandicaps() {
        rows.addHeading(text("handicaps"));
        List<AbstractWidget> buttons = new ArrayList<>();
        AbstractWidget vampire = null;
        for (int i = 0; i < settings.handicaps().size(); i++) {
            if (settings.handicaps().get(i).id().equals(Setting.VAMPIRE)) {
                vampire = handicapButton(i);
            } else {
                buttons.add(handicapButton(i));
            }
        }
        for (int i = 0; i < buttons.size(); i += 2) {
            rows.addPair(buttons.get(i), i + 1 < buttons.size() ? buttons.get(i + 1) : null);
        }
        if (vampire != null) {
            rows.addPair(vampire, toggle(Setting.VAMPIRE_KILLS)); // on its own row, so they are always side by side
        }
    }

    private Button handicapButton(int index) {
        String id = settings.handicaps().get(index).id();
        Button button = Button.builder(Component.empty(),
                        clicked -> send(id, settings.handicaps().get(index).offered() ? 0 : 1))
                .size(WIDGET_WIDTH, 20)
                .build();
        refreshers.add(() -> {
            SettingsPayload.Choice handicap = settings.handicaps().get(index);
            button.active = settings.canEdit() && !handicap.unavailable();
            boolean on = handicap.offered() && !handicap.unavailable();
            button.setMessage(CommonComponents.optionNameValue(handicap.name(),
                    on ? ON : OFF));
            MutableComponent tooltip = handicap.description().copy();
            if (handicap.unavailable()) {
                tooltip.append("\n\n").append(text("handicaps.unavailable"));
            }
            button.setTooltip(Tooltip.create(tooltip));
        });
        return button;
    }

    private SettingSlider slider(Setting setting, int[] steps) {
        SettingSlider slider = new SettingSlider(setting, steps, WIDGET_WIDTH, value(setting),
                value -> send(setting.id, value));
        refreshers.add(() -> {
            slider.show(value(setting));
            slider.active = settings.canEdit();
        });
        return slider;
    }

    private static int[] steps(Setting setting, int size) {
        return IntStream.rangeClosed(setting.min, setting.max).filter(value -> value % size == 0).toArray();
    }

    /** Asks for a second click, because it also resets the whole handicap list. */
    private void resetClicked() {
        if (sureAboutReset) {
            send(ChangeSettingPayload.RESET, 0);
        } else {
            sureAboutReset = true;
            reset.setMessage(text("reset.sure"));
        }
    }

    private void send(String key, int value) {
        sureAboutReset = false;
        ClientPlayNetworking.send(new ChangeSettingPayload(key, value));
    }

    private boolean vampiresOn() {
        return settings.handicaps().stream()
                .anyMatch(handicap -> handicap.id().equals(Setting.VAMPIRE) && handicap.offered());
    }

    private Setting.Situation situation() {
        // A server with an older version does not know the difficulty
        boolean workItOff = settings.values().size() > Setting.WORK_DIFFICULTY.ordinal()
                && value(Setting.ESCAPE) == Escape.WORK_IT_OFF.ordinal();
        return new Setting.Situation(value(Setting.CHOICES), value(Setting.HIDDEN_SQUARE_CHANCE), vampiresOn(),
                settings.stacking(), modes, settings.inventory(), settings.replaceGoals(), workItOff);
    }

    private int value(Setting setting) {
        List<Integer> values = settings.values();
        return setting.ordinal() < values.size() ? values.get(setting.ordinal()) : setting.min;
    }

    private static Component text(String key) {
        return Component.translatable("lockoutsabotage.settings." + key);
    }

    private static Tooltip tip(String key) {
        return Tooltip.create(text(key + ".tip"));
    }

    private Component note() {
        if (settings != null) {
            return text(settings.canEdit() ? "note" : "note.not_allowed");
        }
        if (minecraft.getConnection() == null) {
            return text("note.no_world");
        }
        return text(serverHasMod() ? "note.loading" : "note.no_mod");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, 10, WHITE);
        graphics.centeredText(font, note(), width / 2, 24, GRAY);
    }

    /** Keeps a singleplayer world running, so it can answer. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private final class Rows extends ContainerObjectSelectionList<Row> {
        private Rows() {
            super(SettingsScreen.this.minecraft, SettingsScreen.this.width,
                    SettingsScreen.this.height - TOP - BOTTOM, TOP, ROW_HEIGHT);
        }

        /** @param right null to leave the right side empty */
        private void addPair(AbstractWidget left, AbstractWidget right) {
            addEntry(new Row(null, right == null ? List.of(left) : List.of(left, right)));
        }

        private void addHeading(Component text) {
            addEntry(new Row(text, List.of()));
        }

        @Override
        public int getRowWidth() {
            return 2 * WIDGET_WIDTH + GAP + 4; // Minecraft keeps 2 pixels free on each side
        }
    }

    private static final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final Component heading;
        private final List<AbstractWidget> widgets;

        private Row(Component heading, List<AbstractWidget> widgets) {
            this.heading = heading;
            this.widgets = widgets;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            if (heading != null) {
                graphics.centeredText(Minecraft.getInstance().font, heading, getContentXMiddle(), getContentY() + 8, WHITE);
            }
            int x = getContentX();
            for (AbstractWidget widget : widgets) {
                widget.setX(x);
                widget.setY(getContentY());
                widget.extractRenderState(graphics);
                x += WIDGET_WIDTH + GAP;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return widgets;
        }
    }
}
