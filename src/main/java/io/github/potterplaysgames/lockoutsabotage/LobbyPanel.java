package io.github.potterplaysgames.lockoutsabotage;

import com.mojang.math.Transformation;
import io.github.potterplaysgames.lockoutsabotage.network.PanelTipPayload;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Our main settings above the options wall in Bingo's lobby, made to look like part of it.
 *
 * <p>Bingo has no way to add to its wall. The wall is made of ordinary display entities though, so this finds those,
 * and puts its own next to them. If a Bingo update changes the wall, the panel does not appear and nothing else breaks.
 *
 * <p>Positions on the panel are in blocks from its bottom left corner.
 */
final class LobbyPanel {
    /** What the panel needs from the match. */
    interface Host {
        boolean isLockoutMode();

        int value(Setting setting);

        Setting.Situation situation();

        boolean mayChangeSettings(ServerPlayer player);

        void change(ServerPlayer player, Setting setting, int value);
    }

    /** Bingo tags everything on its wall with this and a random id. */
    private static final String BINGO_TAG = "bingo-";
    private static final int TICKS_BETWEEN_UPDATES = 5;
    /** Bingo's main page is about 9 blocks from the first corner to the last. Its warning page is much smaller. */
    private static final double MIN_WALL_WIDTH = 8;

    private static final double WIDTH = 10.6;
    private static final double ROW = 0.3;
    private static final double GAP = 0.1;
    private static final double THICKNESS = 0.05;
    /** In front of the wall, because the bundled lobby has blocks sticking out above it. */
    private static final double IN_FRONT = 1.1;
    private static final float TEXT_SCALE = 0.55f;

    private static final int LIGHT_TITLE = 3;
    private static final int LIGHT_OFF = 14;
    private static final int LIGHT_ON = 15;
    private static final int TITLE_COLOR = 0xFF9999;
    private static final int OFF_COLOR = 0xAAAAAA;
    private static final int ON_COLOR = 0x000000;

    /** How long a player has to look at a setting to see what it does, in updates. */
    private static final int TIP_DELAY = 2;

    private sealed interface Part {
    }

    private record Box(double x, double y, double width, BlockState block, int light) implements Part {
    }

    private record Label(double x, double y, Component text) implements Part {
    }

    private record Button(double x, double y, double width, Setting setting, int newValue) implements Part {
    }

    /** Where a setting is, so looking at it shows what it does. */
    private record Area(double x, double y, double width, Setting setting) {
    }

    /** The bottom left corner of the panel, and the directions right and towards the players. */
    private record Place(ServerLevel level, Vec3 corner, Vec3 right, Vec3 front, float yaw) {
        Vec3 at(double x, double y, double forward) {
            return corner.add(right.scale(x)).add(0, y, 0).add(front.scale(forward));
        }
    }

    private static final class Looking {
        Setting setting;
        int updates;
        boolean shown;
    }

    private final Host host;
    private final Map<Part, Entity> shown = new HashMap<>();
    private final Map<UUID, Looking> looking = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private List<Area> areas = List.of();
    private Place place;

    LobbyPanel(Host host) {
        this.host = host;
    }

    void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> clicked(player, hand, entity));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> clicked(player, hand, entity));
    }

    void tick(MinecraftServer server) {
        if (server.getTickCount() % TICKS_BETWEEN_UPDATES != 0) {
            return;
        }
        findWall(server);
        if (place == null) {
            clear();
        } else {
            show(layOut());
        }
        showTips(server);
    }

    void clear() {
        shown.values().forEach(Entity::discard);
        shown.clear();
        areas = List.of();
        place = null;
        lastClick.clear();
    }

    // --- Finding Bingo's wall ---

    private void findWall(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (place != null && place.level != level) {
                continue;
            }
            List<Display.BlockDisplay> wall = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Display.BlockDisplay display && !display.isRemoved()
                        && display.entityTags().stream().anyMatch(tag -> tag.startsWith(BINGO_TAG))) {
                    wall.add(display);
                }
            }
            if (wall.isEmpty()) {
                continue;
            }
            if (place == null) {
                place = measure(level, wall);
            }
            return;
        }
        place = null;
    }

    /** @return null if this is not Bingo's main page */
    private static Place measure(ServerLevel level, List<Display.BlockDisplay> wall) {
        float yaw = wall.getFirst().getYRot();
        double angle = Math.toRadians(yaw);
        Vec3 right = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        Vec3 front = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
        double left = Double.MAX_VALUE;
        double end = -Double.MAX_VALUE;
        double top = -Double.MAX_VALUE;
        for (Display.BlockDisplay display : wall) {
            // A block display is placed by its bottom left corner
            left = Math.min(left, display.position().dot(right));
            end = Math.max(end, display.position().dot(right));
            top = Math.max(top, display.getY() + ROW);
        }
        if (end - left < MIN_WALL_WIDTH) {
            return null;
        }
        double depth = wall.getFirst().position().dot(front) + IN_FRONT;
        Vec3 corner = right.scale(left).add(front.scale(depth)).add(0, top + GAP, 0);
        return new Place(level, corner, right, front, yaw);
    }

    // --- What is on it ---

    private List<Part> layOut() {
        List<Part> parts = new ArrayList<>();
        List<Area> newAreas = new ArrayList<>();
        double titleRow = 2 * (ROW + GAP);
        if (!host.isLockoutMode()) {
            // Sabotages only happen in Lockout, so there is nothing to set
            title(parts, 0, Component.translatable("lockoutsabotage.lobby.needs_lockout"));
        } else {
            title(parts, titleRow, Component.translatable("lockoutsabotage.lobby.title"));
            addRow(parts, newAreas, ROW + GAP, List.of(Setting.GOALS_PER_SABOTAGE, Setting.MAX_SABOTAGES,
                    Setting.HIDDEN_SQUARE_CHANCE, Setting.MYSTERY_BOX));
            List<Setting> row = new ArrayList<>(List.of(Setting.ESCAPE, Setting.TARGET));
            if (Setting.WORK_DIFFICULTY.isUseful(host.situation())) {
                row.add(1, Setting.WORK_DIFFICULTY);
            }
            for (Setting forMode : List.of(Setting.STEALING, Setting.HIDDEN_SQUARE_RETURNS)) {
                if (forMode.isUseful(host.situation())) {
                    row.add(forMode);
                }
            }
            addRow(parts, newAreas, 0, row);
        }
        areas = newAreas;
        return parts;
    }

    private static void title(List<Part> parts, double y, Component text) {
        parts.add(new Box(0, y, WIDTH, Blocks.CONCRETE.red().defaultBlockState(), LIGHT_TITLE));
        parts.add(new Label(WIDTH / 2, y, text.copy().withColor(TITLE_COLOR)));
    }

    private void addRow(List<Part> parts, List<Area> newAreas, double y, List<Setting> settings) {
        double width = (WIDTH - GAP * (settings.size() - 1)) / settings.size();
        double x = 0;
        for (Setting setting : settings) {
            int value = host.value(setting);
            boolean useful = setting.isUseful(host.situation());
            newAreas.add(new Area(x, y, width, setting));
            if (setting.kind == Setting.Kind.NUMBER) {
                tile(parts, x, y, ROW, Component.literal("-"), true);
                parts.add(new Button(x, y, ROW, setting, setting.step(value, false)));
                tile(parts, x + width - ROW, y, ROW, Component.literal("+"), true);
                parts.add(new Button(x + width - ROW, y, ROW, setting, setting.step(value, true)));
                double middle = width - 2 * (ROW + GAP);
                tile(parts, x + ROW + GAP, y, middle, nameAndValue(setting, value), false);
                // Changes nothing, but without it a click here would open the book players hold
                parts.add(new Button(x + ROW + GAP, y, middle, setting, value));
            } else {
                boolean on = setting.kind == Setting.Kind.SWITCH && useful && value == 1;
                tile(parts, x, y, width,
                        setting.kind == Setting.Kind.SWITCH ? setting.displayName() : nameAndValue(setting, value), on);
                parts.add(new Button(x, y, width, setting, setting.step(value, true)));
            }
            x += width + GAP;
        }
    }

    private static Component nameAndValue(Setting setting, int value) {
        return Component.translatable("options.generic_value", setting.displayName(), setting.displayValue(value));
    }

    private static void tile(List<Part> parts, double x, double y, double width, Component text, boolean on) {
        Block block = on ? Blocks.CONCRETE.white() : Blocks.CONCRETE.gray();
        parts.add(new Box(x, y, width, block.defaultBlockState(), on ? LIGHT_ON : LIGHT_OFF));
        parts.add(new Label(x + width / 2, y, text.copy().withColor(on ? ON_COLOR : OFF_COLOR)));
    }

    // --- Entities ---

    /** Only replaces what changed. */
    private void show(List<Part> parts) {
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
            }, place.at(box.x, box.y, -THICKNESS), data -> {
                data.store("block_state", BlockState.CODEC, box.block);
                look(data, new Matrix4f().scale((float) box.width, (float) ROW, (float) THICKNESS), box.light);
            });
            case Label label -> prepare(new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            }, place.at(label.x, label.y + ROW / 2 - TEXT_SCALE / 7, 0.005), data -> {
                data.store("text", ComponentSerialization.CODEC, label.text);
                data.putInt("line_width", 1000); // never wraps
                data.putInt("background", 0);
                look(data, new Matrix4f().scale(TEXT_SCALE), LIGHT_ON);
            });
            case Button button -> prepare(new Interaction(EntityTypes.INTERACTION, level) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            }, place.at(button.x + button.width / 2, button.y, -button.width / 2), data -> {
                // As deep as it is wide, so it is moved back until its front is level with the panel
                data.putFloat("width", (float) button.width);
                data.putFloat("height", (float) ROW);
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
        if (!host.mayChangeSettings(player)) {
            player.sendOverlayMessage(Component.translatable("lockoutsabotage.settings.note.not_allowed"));
            return;
        }
        if (button.newValue == host.value(button.setting)) {
            return;
        }
        Vec3 at = player.position();
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(
                SoundEvents.WOODEN_BUTTON_CLICK_ON), SoundSource.BLOCKS, at.x, at.y, at.z, 1, 1, player.getRandom().nextLong()));
        if (!button.setting.isUseful(host.situation())) {
            player.sendOverlayMessage(button.setting.tip(host.situation()));
        } else {
            host.change(player, button.setting, button.newValue);
            show(layOut());
        }
    }

    private void showTips(MinecraftServer server) {
        looking.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Setting setting = lookedAt(player);
            Looking now = looking.computeIfAbsent(player.getUUID(), id -> new Looking());
            if (setting != now.setting) {
                now.setting = setting;
                now.updates = 0;
                if (now.shown) {
                    now.shown = false;
                    sendTip(player, List.of());
                }
            } else if (setting != null && !now.shown && ++now.updates >= TIP_DELAY) {
                now.shown = true;
                sendTip(player, List.of(setting.displayName(), setting.tip(host.situation())));
            }
        }
    }

    private static void sendTip(ServerPlayer player, List<Component> lines) {
        if (ServerPlayNetworking.canSend(player, PanelTipPayload.TYPE)) {
            ServerPlayNetworking.send(player, new PanelTipPayload(lines));
        }
    }

    /** @return null if they are not looking at one of our settings, or are too far away to click it */
    private Setting lookedAt(ServerPlayer player) {
        if (place == null || player.level() != place.level) {
            return null;
        }
        Vec3 eye = player.getEyePosition().subtract(place.corner);
        Vec3 look = player.getLookAngle();
        double towards = -look.dot(place.front);
        double distance = eye.dot(place.front) / towards;
        if (towards <= 0 || distance < 0 || distance > player.entityInteractionRange()) {
            return null;
        }
        Vec3 hit = eye.add(look.scale(distance));
        double x = hit.dot(place.right);
        for (Area area : areas) {
            if (x >= area.x && x <= area.x + area.width && hit.y >= area.y && hit.y <= area.y + ROW) {
                return area.setting;
            }
        }
        return null;
    }
}
