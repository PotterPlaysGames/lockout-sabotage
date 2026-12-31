package io.github.potterplaysgames.lockoutsabotage;

import com.mojang.math.Transformation;
import io.github.potterplaysgames.lockoutsabotage.network.PanelTipPayload;
import io.github.potterplaysgames.lockoutsabotage.network.SettingsPayload;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Our part of the options wall in Bingo's lobby: a "Sabotage" button on Bingo's main page, and the pages behind it.
 *
 * <p>Bingo's wall is made of ordinary display entities, so this finds those, and makes its own the same way, with
 * the sizes Bingo uses, and red where Bingo is green. While one of our pages is open, {@link BingoWall} keeps Bingo's away.
 *
 * <p>Positions are in blocks: right from the left end of the wall, and up from where Bingo counts from, which is a
 * bit above the titles. The position of something is its bottom left corner.
 */
final class LobbyMenu {
    /** What the menu needs from the match. */
    interface Host {
        int value(Setting setting);

        Setting.Situation situation();

        List<SettingsPayload.Choice> handicaps();

        boolean mayChangeSettings(ServerPlayer player);

        /** @param key the id of a setting or a handicap */
        void change(ServerPlayer player, String key, int value);
    }

    private enum Page {
        /** Bingo's own page is there, maybe with our button on it. */
        BINGO,
        SETTINGS,
        HANDICAPS
    }

    /** Bingo tags everything on its wall with this and a random id. */
    private static final String BINGO_TAG = "bingo-";
    private static final int TICKS_BETWEEN_UPDATES = 5;
    /** Bingo changes its page a tick after a click. */
    private static final int TICKS_TO_SEARCH = 3;

    // The same as in Bingo's menu
    private static final double WIDTH = 10.6;
    private static final double ROW = 0.3;
    private static final double GAP = 0.1;
    private static final double TITLE_Y = -0.5;
    private static final double BOTTOM_Y = -2.6;
    private static final double BOTTOM_ROW = 0.4;
    private static final double BACK_WIDTH = 0.8;
    private static final double BACK_HEIGHT = 2.4;
    private static final double THICKNESS = 0.05;
    private static final double BEHIND_TEXT = 0.051;
    private static final double MARK_X = 0.15;
    private static final float TEXT_SCALE = 0.7f;
    private static final float BACK_SCALE = 3.5f;
    private static final int LIGHT_TITLE = 3;
    private static final int LIGHT_PAGE_BUTTON = 8;
    private static final int LIGHT_OFF = 14;
    private static final int LIGHT_ON = 15;
    private static final int TITLE_COLOR = 0xFF9999;
    private static final int OFF_COLOR = 0xAAAAAA;
    private static final int ON_COLOR = 0x000000;
    private static final int MARK_COLOR = 0xAA0000;
    private static final int VALUE_COLOR = 0xFFFFFF;

    /** The red behind our pages, a bit larger than they are. */
    private static final int TINT = 0x34B00000;
    private static final double TINT_MARGIN = 0.15;
    /** How large Minecraft draws the background of a single space: 5 by 10 pixels, half a pixel off the middle. */
    private static final double SPACE_WIDTH = 0.125;
    private static final double SPACE_HEIGHT = 0.25;
    private static final double SPACE_OFFSET = 0.0125;

    /** Where "More..." and "Re-roll Card" are on Bingo's main page. No other page has buttons in both places. */
    private static final double MORE_X = 2.6;
    private static final double REROLL_X = 6.4;
    private static final double TOLERANCE = 0.02;
    /** Our button is next to "Features", which BingoGameModesMixin makes smaller. */
    private static final double OPEN_X = 1.3;
    private static final double OPEN_WIDTH = 1.2;

    private static final double COLUMNS_X = BACK_WIDTH + GAP;
    private static final double NUMBERS_WIDTH = 2.4;
    private static final double CHOICES_WIDTH = 2.1;
    private static final double EXTRAS_WIDTH = 2.8;
    private static final int HANDICAP_COLUMNS = 4;
    private static final int HANDICAP_ROWS = 4;
    private static final int HANDICAPS_PER_PAGE = HANDICAP_COLUMNS * HANDICAP_ROWS;

    /** How long a player has to look at a button to see what it does, in updates. */
    private static final int TIP_DELAY = 2;

    /** What a click does. */
    private sealed interface Action {
    }

    /** Changes nothing, but without a button there a click would open the book players hold. */
    private record Nothing() implements Action {
    }

    private record Change(String key, int value) implements Action {
    }

    private record Open(Page page, int handicapPage) implements Action {
    }

    /** Only tells the player why it does nothing right now. */
    private record Blocked(Component reason) implements Action {
    }

    private sealed interface Part {
    }

    private record Box(double x, double y, double width, double height, BlockState block, int light) implements Part {
    }

    /** @param x the middle of the text */
    private record Label(double x, double y, float scale, Component text, boolean shadow) implements Part {
    }

    /** A see-through color. */
    private record Tint(double x, double y, double width, double height, int color) implements Part {
    }

    private record Button(double x, double y, double width, double height, Action action, boolean on) implements Part {
    }

    /** What something on the wall is for. */
    private record Tip(Component title, Component text) {
    }

    /** Where to look to see a tip. */
    private record Area(double x, double y, double width, double height, Tip tip) {
    }

    /** Where positions count from, and the directions right and towards the players. */
    private record Place(ServerLevel level, Vec3 origin, Vec3 right, Vec3 front, float yaw) {
        Vec3 at(double x, double y, double forward) {
            return origin.add(right.scale(x)).add(0, y, 0).add(front.scale(forward));
        }
    }

    private static final class Looking {
        Tip tip;
        int updates;
        boolean shown;
    }

    private final Host host;
    private final Map<Part, Entity> shown = new HashMap<>();
    private final Map<UUID, Looking> looking = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private final List<Part> parts = new ArrayList<>();
    private final List<Area> areas = new ArrayList<>();
    private Page page = Page.BINGO;
    private int handicapPage;
    /** Null while there is no wall, or Bingo shows a page without our button. */
    private Place place;
    /** One of the buttons on Bingo's main page. Bingo removes it when it goes to another page. */
    private Entity mainPageButton;
    private int ticksToSearch;

    LobbyMenu(Host host) {
        this.host = host;
    }

    void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> clicked(player, hand, entity));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> clicked(player, hand, entity));
    }

    void tick(MinecraftServer server) {
        boolean update = server.getTickCount() % TICKS_BETWEEN_UPDATES == 0;
        boolean changedPage = BingoWall.hasChangedPage();
        if (!BingoWall.wasTicked()) {
            clear(); // there is no wall
        } else if (changedPage) {
            open(Page.BINGO, 0);
        }
        if (page == Page.BINGO && (mainPageButton == null || mainPageButton.isRemoved())) {
            takeAway();
            place = null;
            if (update || ticksToSearch > 0) {
                ticksToSearch--;
                findMainPage(server);
            }
        }
        // Bingo's page has to be gone first, so the two are never on top of each other
        boolean mayShow = place != null && (page == Page.BINGO || BingoWall.isEmpty());
        if (mayShow && (update || shown.isEmpty())) {
            show();
        }
        if (update) {
            showTips(server);
        }
    }

    /** Also closes our page, so Bingo's is there again the next time. */
    void clear() {
        takeAway();
        BingoWall.cover(false);
        page = Page.BINGO;
        place = null;
        mainPageButton = null;
        lastClick.clear();
    }

    private void takeAway() {
        shown.values().forEach(Entity::discard);
        shown.clear();
        areas.clear();
    }

    private void open(Page newPage, int newHandicapPage) {
        Page oldPage = page;
        page = newPage;
        handicapPage = newHandicapPage;
        if (oldPage != Page.BINGO && newPage != Page.BINGO) {
            show();
            return;
        }
        takeAway();
        BingoWall.cover(newPage != Page.BINGO);
        if (newPage == Page.BINGO) {
            place = null;
            mainPageButton = null;
            ticksToSearch = TICKS_TO_SEARCH;
        }
    }

    // --- Finding Bingo's main page ---

    private void findMainPage(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            List<Display.BlockDisplay> wall = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Display.BlockDisplay display && !display.isRemoved()
                        && display.entityTags().stream().anyMatch(tag -> tag.startsWith(BINGO_TAG))) {
                    wall.add(display);
                }
            }
            if (!wall.isEmpty()) {
                measure(level, wall);
                return;
            }
        }
    }

    /** Leaves everything as it is if this is another page, or if a Bingo update moved the buttons. */
    private void measure(ServerLevel level, List<Display.BlockDisplay> wall) {
        float yaw = wall.getFirst().getYRot();
        double angle = Math.toRadians(yaw);
        Vec3 right = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        Vec3 front = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
        double left = Double.MAX_VALUE;
        double top = -Double.MAX_VALUE;
        for (Display.BlockDisplay display : wall) {
            // A block display is placed by its bottom left corner
            left = Math.min(left, display.position().dot(right));
            top = Math.max(top, display.getY());
        }
        double depth = wall.getFirst().position().dot(front) + BEHIND_TEXT;
        Place found = new Place(level, right.scale(left).add(front.scale(depth)).add(0, top - TITLE_Y, 0),
                right, front, yaw);
        Entity more = at(wall, found.at(MORE_X, BOTTOM_Y, -BEHIND_TEXT));
        if (more != null && at(wall, found.at(REROLL_X, BOTTOM_Y, -BEHIND_TEXT)) != null) {
            place = found;
            mainPageButton = more;
        }
    }

    private static Entity at(List<Display.BlockDisplay> wall, Vec3 position) {
        return wall.stream().filter(display -> display.position().closerThan(position, TOLERANCE)).findAny().orElse(null);
    }

    // --- The pages ---

    private void layOut() {
        parts.clear();
        areas.clear();
        switch (page) {
            case BINGO -> layOutOpenButton();
            case SETTINGS -> layOutSettings();
            case HANDICAPS -> layOutHandicaps();
        }
    }

    private void layOutOpenButton() {
        redButton(OPEN_X, BOTTOM_Y, OPEN_WIDTH, text("title"), new Open(Page.SETTINGS, 0),
                new Tip(text("title"), text("open.tip")));
    }

    private void layOutSettings() {
        frame(Page.BINGO);
        double x = COLUMNS_X;
        title(x, TITLE_Y, NUMBERS_WIDTH, text("title"));
        double y = TITLE_Y;
        for (Setting setting : List.of(Setting.GOALS_PER_SABOTAGE, Setting.MAX_SABOTAGES, Setting.CHOICES,
                Setting.SECONDS_TO_CHOOSE)) {
            y -= ROW + GAP;
            number(x, y, NUMBERS_WIDTH, setting, shortValue(setting));
        }
        cycle(x, NUMBERS_WIDTH, Setting.SABOTAGES, text("sabotages." + host.value(Setting.SABOTAGES)));

        x += NUMBERS_WIDTH + GAP;
        options(x, Setting.TARGET);
        redButton(x, BOTTOM_Y, CHOICES_WIDTH, text("handicaps"), new Open(Page.HANDICAPS, 0),
                new Tip(text("handicaps"), text("handicaps.tip")));

        x += CHOICES_WIDTH + GAP;
        options(x, Setting.ESCAPE);
        if (Setting.WORK_DIFFICULTY.isUseful(host.situation())) {
            title(x, BOTTOM_Y + BOTTOM_ROW + GAP, CHOICES_WIDTH, Setting.WORK_DIFFICULTY.displayName());
            cycle(x, CHOICES_WIDTH, Setting.WORK_DIFFICULTY,
                    Setting.WORK_DIFFICULTY.displayValue(host.value(Setting.WORK_DIFFICULTY)));
        }

        x += CHOICES_WIDTH + GAP;
        title(x, TITLE_Y, EXTRAS_WIDTH, text("extras"));
        y = TITLE_Y - ROW - GAP;
        number(x, y, EXTRAS_WIDTH, Setting.HIDDEN_SQUARE_CHANCE, Component.translatable("options.generic_value",
                Setting.HIDDEN_SQUARE_CHANCE.displayName(), shortValue(Setting.HIDDEN_SQUARE_CHANCE)));
        for (Setting setting : List.of(Setting.HIDDEN_SQUARE_RETURNS, Setting.MYSTERY_BOX, Setting.STEALING,
                Setting.LINE_BONUS, Setting.SECRET_HANDICAPS, Setting.SINGLE_USE)) {
            boolean useful = setting.isUseful(host.situation());
            // The others are for modes that are off. At most three of them are on together, which just fits.
            if (useful || setting == Setting.MYSTERY_BOX) {
                y -= ROW + GAP;
                int value = host.value(setting);
                Component tip = setting.tip(host.situation());
                option(x, y, EXTRAS_WIDTH, setting.displayName(), useful && value == 1,
                        useful ? new Change(setting.id, setting.step(value, true)) : new Blocked(tip),
                        new Tip(setting.displayName(), tip));
            }
        }
    }

    private void layOutHandicaps() {
        frame(Page.SETTINGS);
        double width = WIDTH - COLUMNS_X;
        title(COLUMNS_X, TITLE_Y, width, Component.translatable("lockoutsabotage.settings.handicaps"));

        List<SettingsPayload.Choice> handicaps = host.handicaps().stream()
                .sorted(Comparator.comparing(SettingsPayload.Choice::id)).toList();
        int pages = Math.ceilDiv(handicaps.size(), HANDICAPS_PER_PAGE);
        double tile = (width + GAP) / HANDICAP_COLUMNS - GAP;
        for (int i = 0; i < HANDICAPS_PER_PAGE; i++) {
            int index = handicapPage * HANDICAPS_PER_PAGE + i;
            if (index >= handicaps.size()) {
                break;
            }
            SettingsPayload.Choice handicap = handicaps.get(index);
            // Down first, like a list
            double x = COLUMNS_X + i / HANDICAP_ROWS * (tile + GAP);
            double y = TITLE_Y - (i % HANDICAP_ROWS + 1) * (ROW + GAP);
            Component unavailable = Component.translatable("lockoutsabotage.settings.handicaps.unavailable");
            boolean on = handicap.offered() && !handicap.unavailable();
            option(x, y, tile, handicap.name(), on,
                    handicap.unavailable() ? new Blocked(unavailable) : new Change(handicap.id(), on ? 0 : 1),
                    new Tip(handicap.name(), handicap.unavailable() ? unavailable : handicap.description()));
        }

        MutableComponent dots = Component.empty();
        for (int i = 0; i < pages; i++) {
            dots.append(Component.literal((i == 0 ? "" : " ") + (i == handicapPage ? "■" : "◇"))
                    .withColor(i == handicapPage ? VALUE_COLOR : OFF_COLOR));
        }
        stepper(COLUMNS_X, BOTTOM_Y, width, BOTTOM_ROW, "«", dots, "»",
                new Open(Page.HANDICAPS, Math.floorMod(handicapPage - 1, pages)),
                new Open(Page.HANDICAPS, Math.floorMod(handicapPage + 1, pages)));
    }

    /** A setting with a title and a button for each option. */
    private void options(double x, Setting setting) {
        title(x, TITLE_Y, CHOICES_WIDTH, setting.displayName());
        double y = TITLE_Y;
        for (int option = setting.min; option <= setting.max; option++) {
            y -= ROW + GAP;
            option(x, y, CHOICES_WIDTH, setting.displayValue(option), host.value(setting) == option,
                    new Change(setting.id, option),
                    new Tip(setting.displayValue(option), text(setting.id + "." + option + ".tip")));
        }
    }

    /** Goes through the options one by one. For the bottom of a column. */
    private void cycle(double x, double width, Setting setting, Component text) {
        int value = host.value(setting);
        stepper(x, BOTTOM_Y, width, BOTTOM_ROW, "«", text, "»",
                new Change(setting.id, value == setting.min ? setting.max : value - 1),
                new Change(setting.id, setting.step(value, true)));
        areas.add(new Area(x, BOTTOM_Y, width, BOTTOM_ROW, tip(setting)));
    }

    private void number(double x, double y, double width, Setting setting, Component text) {
        int value = host.value(setting);
        stepper(x, y, width, ROW, "-", text, "+", new Change(setting.id, setting.step(value, false)),
                new Change(setting.id, setting.step(value, true)));
        areas.add(new Area(x, y, width, ROW, tip(setting)));
    }

    /** The value of a number, in words that make sense without the name of the setting. */
    private Component shortValue(Setting setting) {
        int value = host.value(setting);
        return switch (setting) {
            case GOALS_PER_SABOTAGE -> value == 1 ? text("goals.one") : text("goals", value);
            case MAX_SABOTAGES -> value == 0 ? text("limit.none") : text("limit", value);
            case CHOICES -> value == 1 ? text("choices.one") : text("choices", value);
            case SECONDS_TO_CHOOSE -> text("seconds", value);
            default -> setting.displayValue(value);
        };
    }

    private Tip tip(Setting setting) {
        return new Tip(setting.displayName(), setting.tip(host.situation()));
    }

    private static MutableComponent text(String key, Object... values) {
        return Component.translatable("lockoutsabotage.lobby." + key, values);
    }

    // --- What pages are made of ---

    private void title(double x, double y, double width, Component text) {
        parts.add(new Box(x, y, width, ROW, Blocks.CONCRETE.red().defaultBlockState(), LIGHT_TITLE));
        parts.add(new Label(x + width / 2, y + ROW / 2 - GAP, TEXT_SCALE, text.copy().withColor(TITLE_COLOR), false));
    }

    /** What all of our pages have: the red behind them, and the way back. */
    private void frame(Page back) {
        parts.add(new Tint(-TINT_MARGIN, BOTTOM_Y - TINT_MARGIN, WIDTH + 2 * TINT_MARGIN,
                TITLE_Y + ROW - BOTTOM_Y + 2 * TINT_MARGIN, TINT));
        tile(0, BOTTOM_Y, BACK_WIDTH, BACK_HEIGHT, Component.literal("⬅").withColor(OFF_COLOR), BACK_SCALE, false,
                LIGHT_PAGE_BUTTON, new Open(back, 0));
    }

    /** A button that goes to one of our pages. */
    private void redButton(double x, double y, double width, Component text, Action action, Tip tip) {
        // Brighter on our own page, to stand out from the red around it
        parts.add(new Box(x, y, width, BOTTOM_ROW, Blocks.CONCRETE.red().defaultBlockState(),
                page == Page.BINGO ? LIGHT_PAGE_BUTTON : LIGHT_OFF));
        parts.add(new Label(x + width / 2, y + BOTTOM_ROW / 2 - TEXT_SCALE / 7, TEXT_SCALE,
                text.copy().withColor(TITLE_COLOR), false));
        parts.add(new Button(x, y, width, BOTTOM_ROW, action, false));
        areas.add(new Area(x, y, width, BOTTOM_ROW, tip));
    }

    /** A button that is on or off. */
    private void option(double x, double y, double width, Component text, boolean on, Action action, Tip tip) {
        tile(x, y, width, ROW, text.copy().withColor(on ? ON_COLOR : OFF_COLOR), TEXT_SCALE, on,
                on ? LIGHT_ON : LIGHT_OFF, action);
        mark(x, y, ROW, on ? "◆" : "◇", on ? MARK_COLOR : OFF_COLOR);
        areas.add(new Area(x, y, width, ROW, tip));
    }

    /** A value with a button on each side. */
    private void stepper(double x, double y, double width, double height, String less, Component value, String more,
                         Action onLess, Action onMore) {
        tile(x, y, height, height, Component.literal(less).withColor(ON_COLOR), TEXT_SCALE, true, LIGHT_ON, onLess);
        tile(x + width - height, y, height, height, Component.literal(more).withColor(ON_COLOR), TEXT_SCALE, true,
                LIGHT_ON, onMore);
        double middle = width - 2 * (height + GAP);
        parts.add(new Box(x + height + GAP, y, middle, height, Blocks.CONCRETE.gray().defaultBlockState(), LIGHT_OFF));
        parts.add(new Label(x + width / 2, y + height / 2 - GAP, TEXT_SCALE, value, true));
        parts.add(new Button(x + height + GAP, y, middle, height, new Nothing(), false));
    }

    private void tile(double x, double y, double width, double height, Component text, float scale, boolean on,
                      int light, Action action) {
        Block block = on ? Blocks.CONCRETE.white() : Blocks.CONCRETE.gray();
        parts.add(new Box(x, y, width, height, block.defaultBlockState(), light));
        parts.add(new Label(x + width / 2, y + height / 2 - scale / 7, scale, text, false));
        parts.add(new Button(x, y, width, height, action, on));
    }

    /** The small sign at the left of a button. */
    private void mark(double x, double y, double height, String sign, int color) {
        parts.add(new Label(x + MARK_X, y + height / 2 - GAP, TEXT_SCALE, Component.literal(sign).withColor(color), false));
    }

    // --- Entities ---

    /** Only replaces what changed. */
    private void show() {
        if (!place.level.isLoaded(BlockPos.containing(place.origin))) {
            return; // nobody is near
        }
        layOut();
        Set<Part> wanted = new HashSet<>(parts);
        shown.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey()) && !entry.getValue().isRemoved()) {
                return false;
            }
            entry.getValue().discard();
            return true;
        });
        for (Part part : wanted) {
            if (!shown.containsKey(part)) {
                Entity entity = create(part);
                if (place.level.addFreshEntity(entity)) {
                    shown.put(part, entity);
                }
            }
        }
    }

    private Entity create(Part part) {
        ServerLevel level = place.level;
        // None of these are saved with the world, so a crash cannot leave them behind
        return switch (part) {
            case Box box -> prepare(new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            }, place.at(box.x, box.y, -BEHIND_TEXT), data -> {
                data.store("block_state", BlockState.CODEC, box.block);
                look(data, new Matrix4f().scale((float) box.width, (float) box.height, (float) THICKNESS), box.light);
            });
            case Label label -> prepare(new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            }, place.at(label.x, label.y, 0.005), data -> {
                data.store("text", ComponentSerialization.CODEC, label.text);
                data.putInt("line_width", 1000); // never wraps
                data.putInt("background", 0);
                data.putBoolean("shadow", label.shadow);
                look(data, new Matrix4f().scale(label.scale), LIGHT_ON);
            });
            case Tint tint -> {
                double scale = tint.width / SPACE_WIDTH;
                // Between the front and the back of the buttons, so it only shows around them
                yield prepare(new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level) {
                    @Override
                    public boolean shouldBeSaved() {
                        return false;
                    }
                }, place.at(tint.x + tint.width / 2 - SPACE_OFFSET * scale, tint.y, -THICKNESS / 2), data -> {
                    data.store("text", ComponentSerialization.CODEC, Component.literal(" "));
                    data.putInt("background", tint.color);
                    look(data, new Matrix4f().scale((float) scale, (float) (tint.height / SPACE_HEIGHT), 1), LIGHT_ON);
                });
            }
            case Button button -> prepare(new Interaction(EntityTypes.INTERACTION, level) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            }, place.at(button.x + button.width / 2, button.y, -button.width / 2), data -> {
                // As deep as it is wide, so it is moved back until its front is level with the wall
                data.putFloat("width", (float) button.width);
                data.putFloat("height", (float) button.height);
                data.putBoolean("response", true);
            });
        };
    }

    private static void look(TagValueOutput data, Matrix4f shape, int light) {
        data.store("transformation", Transformation.EXTENDED_CODEC, new Transformation(shape));
        data.store("brightness", Brightness.CODEC, new Brightness(0, light));
    }

    /** Display entities can only be set up from saved data, like /summon does. */
    private Entity prepare(Entity entity, Vec3 position, Consumer<TagValueOutput> fill) {
        TagValueOutput data = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, place.level.registryAccess());
        fill.accept(data);
        entity.load(TagValueInput.create(ProblemReporter.DISCARDING, place.level.registryAccess(), data.buildResult()));
        entity.snapTo(position, place.yaw, 0);
        return entity;
    }

    // --- Players ---

    private InteractionResult clicked(Player clicker, InteractionHand hand, Entity entity) {
        if (!(clicker instanceof ServerPlayer player) || !(entity instanceof Interaction)) {
            return InteractionResult.PASS;
        }
        for (Map.Entry<Part, Entity> entry : shown.entrySet()) {
            if (entry.getValue() == entity && entry.getKey() instanceof Button button) {
                long now = player.level().getGameTime();
                if (hand == InteractionHand.MAIN_HAND && !Long.valueOf(now).equals(lastClick.put(player.getUUID(), now))) {
                    press(player, button);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    private void press(ServerPlayer player, Button button) {
        if (button.action instanceof Nothing) {
            return;
        }
        // Everyone sees the same wall, so only they may turn its pages too
        if (!host.mayChangeSettings(player)) {
            player.sendOverlayMessage(Component.translatable("lockoutsabotage.settings.note.not_allowed"));
            return;
        }
        Vec3 at = player.position();
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(
                button.on ? SoundEvents.WOODEN_BUTTON_CLICK_ON : SoundEvents.WOODEN_BUTTON_CLICK_OFF),
                SoundSource.BLOCKS, at.x, at.y, at.z, 1, 1, player.getRandom().nextLong()));
        switch (button.action) {
            case Nothing ignored -> {
            }
            case Blocked blocked -> player.sendOverlayMessage(blocked.reason);
            case Open open -> open(open.page, open.handicapPage);
            case Change change -> {
                Setting setting = Setting.byId(change.key);
                if (setting == null || host.value(setting) != change.value) {
                    host.change(player, change.key, change.value);
                    show();
                }
            }
        }
    }

    private void showTips(MinecraftServer server) {
        looking.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Tip tip = lookedAt(player);
            Looking now = looking.computeIfAbsent(player.getUUID(), id -> new Looking());
            if (!Objects.equals(tip, now.tip)) {
                now.tip = tip;
                now.updates = 0;
                if (now.shown) {
                    now.shown = false;
                    sendTip(player, List.of());
                }
            } else if (tip != null && !now.shown && ++now.updates >= TIP_DELAY) {
                now.shown = true;
                sendTip(player, List.of(tip.title, tip.text));
            }
        }
    }

    private static void sendTip(ServerPlayer player, List<Component> lines) {
        if (ServerPlayNetworking.canSend(player, PanelTipPayload.TYPE)) {
            ServerPlayNetworking.send(player, new PanelTipPayload(lines));
        }
    }

    /** @return null if they are not looking at one of our buttons, or are too far away to click it */
    private Tip lookedAt(ServerPlayer player) {
        if (place == null || player.level() != place.level) {
            return null;
        }
        Vec3 eye = player.getEyePosition().subtract(place.origin);
        Vec3 look = player.getLookAngle();
        double towards = -look.dot(place.front);
        double distance = eye.dot(place.front) / towards;
        if (towards <= 0 || distance < 0 || distance > player.entityInteractionRange()) {
            return null;
        }
        Vec3 hit = eye.add(look.scale(distance));
        double x = hit.dot(place.right);
        for (Area area : areas) {
            if (x >= area.x && x <= area.x + area.width && hit.y >= area.y && hit.y <= area.y + area.height) {
                return area.tip;
            }
        }
        return null;
    }
}
