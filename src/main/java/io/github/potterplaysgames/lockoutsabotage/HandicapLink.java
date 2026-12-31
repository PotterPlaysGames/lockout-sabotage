package io.github.potterplaysgames.lockoutsabotage;

import com.handicap.Handicap;
import com.handicap.HandicapConfig;
import com.handicap.HandicapManager;
import com.handicap.HandicapState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** The only class that touches Handicap. Everything else refers to handicaps by id. */
public final class HandicapLink {
    /** Handicaps this mod handed out, so the match end leaves everyone else's alone. */
    private final Map<UUID, EnumSet<Handicap>> given = new HashMap<>();

    /**
     * Handicap's on-screen list starts at the middle right, on top of the bingo scoreboard. Moves it to the
     * bottom right, unless the player already moved it. Call this on the client only.
     */
    public static void moveListOffScoreboard() {
        if (HandicapConfig.hudPosition().equals("middle_right")) {
            int from = HandicapConfig.HUD_POSITIONS.indexOf("middle_right");
            HandicapConfig.cycleHudPosition(HandicapConfig.HUD_POSITIONS.indexOf("bottom_right") - from);
        }
    }

    /** Handicap's Kleptomania means they can't get rid of items. */
    public static boolean mustKeepItems(ServerPlayer player) {
        HandicapState state = HandicapManager.state();
        return state != null && state.has(player.getUUID(), Handicap.KLEPTOMANIA);
    }

    boolean isSyncOn() {
        return HandicapManager.state().sync();
    }

    boolean isStackingOn() {
        return HandicapManager.state().stacking();
    }

    boolean isKeptOnDeath() {
        return HandicapManager.state().keepOnDeath();
    }

    boolean exists(String id) {
        return Handicap.byId(id) != null;
    }

    Component name(String id) {
        return Handicap.byId(id).displayName();
    }

    Component description(String id) {
        return Handicap.byId(id).description();
    }

    List<String> all() {
        return Arrays.stream(Handicap.values()).map(handicap -> handicap.id).toList();
    }

    /** False if it is turned off in Handicap's settings. */
    boolean isEnabled(String id) {
        return !HandicapManager.state().isDisabled(Handicap.byId(id));
    }

    /** Whether Handicap lets this player change its game rules: operators and the host, or everyone if set to. */
    boolean mayChangeSettings(ServerPlayer player) {
        return HandicapConfig.allows(player.createCommandSourceStack());
    }

    /** Everything a player has, including handicaps that did not come from this mod. */
    List<String> heldBy(ServerPlayer player) {
        return HandicapManager.state().get(player.getUUID()).stream().map(handicap -> handicap.id).toList();
    }

    /** @return false if they already had it or it is disabled */
    boolean give(ServerPlayer player, String id) {
        Handicap handicap = Handicap.byId(id);
        if (!HandicapManager.give(player, handicap, true)) {
            return false;
        }
        EnumSet<Handicap> ours = given.computeIfAbsent(player.getUUID(), key -> EnumSet.noneOf(Handicap.class));
        ours.add(handicap);
        // Forget any that this one replaced, or that death or a time limit took away
        ours.retainAll(HandicapManager.state().get(player.getUUID()));
        return true;
    }

    /** Takes away one handicap, wherever it came from. */
    void remove(ServerPlayer player, String id) {
        Handicap handicap = Handicap.byId(id);
        HandicapManager.remove(player, handicap, false);
        EnumSet<Handicap> ours = given.get(player.getUUID());
        if (ours != null) {
            ours.remove(handicap);
        }
    }

    /** Takes away everything they have, as Handicap itself does when a new one replaces the old. */
    void removeAll(ServerPlayer player) {
        for (Handicap handicap : EnumSet.copyOf(HandicapManager.state().get(player.getUUID()))) {
            HandicapManager.remove(player, handicap, false);
        }
        given.remove(player.getUUID());
    }

    /** What this mod gave to each player, by id. */
    Map<UUID, List<String>> given() {
        Map<UUID, List<String>> ids = new HashMap<>();
        given.forEach((player, handicaps) -> ids.put(player, handicaps.stream().map(handicap -> handicap.id).toList()));
        return ids;
    }

    /** Remembers what this mod gave before the server stopped. */
    void restoreGiven(Map<UUID, List<String>> saved) {
        given.clear();
        saved.forEach((player, ids) -> {
            EnumSet<Handicap> handicaps = EnumSet.noneOf(Handicap.class);
            ids.stream().map(Handicap::byId).filter(Objects::nonNull).forEach(handicaps::add);
            given.put(player, handicaps);
        });
    }

    /** Takes back what this mod gave, including from players who have left. */
    void removeAllGiven(MinecraftServer server) {
        if (given.isEmpty()) {
            return;
        }
        HandicapState state = HandicapManager.state();
        given.forEach((id, handicaps) -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            for (Handicap handicap : handicaps) {
                if (player != null) {
                    HandicapManager.remove(player, handicap, false);
                } else {
                    state.remove(id, handicap);
                }
            }
        });
        given.clear();
        state.save();
    }
}
