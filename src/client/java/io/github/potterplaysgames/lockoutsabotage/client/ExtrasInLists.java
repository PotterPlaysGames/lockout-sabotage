package io.github.potterplaysgames.lockoutsabotage.client;

import com.handicap.Handicap;
import io.github.potterplaysgames.lockoutsabotage.client.mixin.HandicapInvoker;
import io.github.potterplaysgames.lockoutsabotage.network.ExtrasPayload;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Puts this mod's own handicaps in Handicap's two lists: the one on screen and the one next to the inventory.
 * Those can only draw Handicap's enum, so each of ours gets a stand-in. Handicap itself never sees the stand-ins:
 * they are not in {@code Handicap.values()}, and only the lists ask for them. Also knows which names to hide.
 */
public final class ExtrasInLists {
    /** Stand-ins have this in front of their id, which is also where their texts start. */
    public static final String PREFIX = "lockoutsabotage.handicap.";
    private static final int FIRST_ORDINAL = 1000; // only picks the color of the dot

    private static final Map<String, Handicap> STAND_INS = new HashMap<>();
    private static List<Handicap> active = List.of();
    private static List<String> secret = List.of();

    private ExtrasInLists() {
    }

    static void show(ExtrasPayload payload) {
        secret = payload.secret();
        active = payload.ids().stream().map(id -> STAND_INS.computeIfAbsent(id, newId -> HandicapInvoker.create(
                newId, FIRST_ORDINAL + STAND_INS.size(), PREFIX + newId))).toList();
    }

    public static Handicap[] addTo(Handicap[] handicaps) {
        return active.isEmpty() ? handicaps
                : Stream.concat(Arrays.stream(handicaps), active.stream()).toArray(Handicap[]::new);
    }

    /** Whether the player may not know that they have it. */
    public static boolean isSecret(Handicap handicap) {
        return secret.contains(isStandIn(handicap) ? handicap.id.substring(PREFIX.length()) : handicap.id);
    }

    public static boolean isStandIn(Handicap handicap) {
        return handicap.id.startsWith(PREFIX);
    }
}
