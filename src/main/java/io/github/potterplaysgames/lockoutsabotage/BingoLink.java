package io.github.potterplaysgames.lockoutsabotage;

import me.jfenn.bingo.api.BingoEvents;
import me.jfenn.bingo.api.IBingoApi;
import me.jfenn.bingo.api.card.ICard;
import me.jfenn.bingo.api.card.ICardEntryAccess;
import me.jfenn.bingo.api.data.BingoGameStatus;
import me.jfenn.bingo.api.data.IBingoTeam;
import me.jfenn.bingo.api.options.BingoWinCondition;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The only class that touches Yet Another Bingo.
 *
 * <p>Bingo has no "goal completed" event, so this checks the cards at the end of every tick.
 * Bingo scores goals at the start of a tick, so claims are seen in the same tick they happen.
 */
final class BingoLink {
    interface Listener {
        void matchStarted(MinecraftServer server);

        /** Called as soon as the card is known, and again if the server restarts during the match. */
        void cardReady(List<String> unclaimedGoals);

        void goalClaimed(GoalClaim claim);

        void matchEnded(MinecraftServer server);
    }

    private final Listener listener;
    private final GoalTracker tracker = new GoalTracker();
    /** What was on the card at the last check. */
    private Map<String, ICardEntryAccess> lastEntries = Map.of();
    private List<String> unclaimed = List.of();
    private IBingoApi api;
    private boolean cardReported;

    BingoLink(Listener listener) {
        this.listener = listener;
    }

    void register() {
        BingoEvents.INIT.register(newApi -> api = newApi);
        BingoEvents.CLOSE.register(ignored -> {
            api = null;
            lastEntries = Map.of();
            cardReported = false;
        });
        BingoEvents.GAME_STARTED.register(event -> {
            tracker.reset();
            lastEntries = Map.of();
            cardReported = false;
            listener.matchStarted(api.getServer());
        });
        BingoEvents.GAME_ENDED.register(event -> {
            // The winning goal ends the match before the end-of-tick check, so look once more.
            checkCards(true);
            tracker.reset();
            listener.matchEnded(api.getServer());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (api != null && api.getGame().getStatus() == BingoGameStatus.PLAYING) {
                checkCards(false);
            }
        });
    }

    /** @return the running server, or null before it has started */
    MinecraftServer server() {
        return api == null ? null : api.getServer();
    }

    /** Every other team with someone online, and how many goals it has. */
    Map<String, Integer> rivalsOf(GoalClaim claim) {
        Map<String, Integer> rivals = new LinkedHashMap<>();
        for (IBingoTeam team : api.getTeams()) {
            if (!team.getId().equals(claim.team()) && !playersOn(team.getId()).isEmpty()) {
                rivals.put(team.getId(), team.getScore().getItems());
            }
        }
        return rivals;
    }

    /** Everyone online on this team. */
    List<ServerPlayer> playersOn(String teamId) {
        List<ServerPlayer> players = new ArrayList<>();
        for (IBingoTeam team : api.getTeams()) {
            if (team.getId().equals(teamId)) {
                for (UUID id : team.getPlayers()) {
                    ServerPlayer player = api.getServer().getPlayerList().getPlayer(id);
                    if (player != null) {
                        players.add(player);
                    }
                }
            }
        }
        return players;
    }

    /** The team's name in its color. Bingo keeps its teams on the scoreboard under the same id. */
    Component teamName(String teamId) {
        PlayerTeam team = api.getServer().getScoreboard().getPlayerTeam(teamId);
        return team == null ? Component.literal(teamId)
                : team.getDisplayName().copy().withStyle(style -> team.getColor()
                        .map(color -> style.withColor(color.rgb())).orElse(style));
    }

    private void checkCards(boolean matchEnded) {
        if (api == null) {
            return;
        }

        Map<String, String> owners = new LinkedHashMap<>();
        Map<String, ICardEntryAccess> entries = new LinkedHashMap<>();
        Map<String, IBingoTeam> teams = new LinkedHashMap<>();
        boolean canLose = false;
        for (IBingoTeam team : api.getTeams()) {
            ICard card = api.getCards().getTeamCard(team.getId());
            if (card == null || !card.getOptions().isLockoutMode()) {
                continue;
            }
            canLose |= card.getOptions().isInventoryMode();
            teams.put(team.getId(), team);
            for (ICardEntryAccess entry : card.entries()) {
                String goal = card.getId() + "/" + entry.getObjectiveId();
                entries.put(goal, entry);
                // Teams share a card, so do not let the other team's null hide the owner
                if (owners.get(goal) == null) {
                    owners.put(goal, entry.hasTeamAchieved(team.getId()) ? team.getId() : null);
                }
            }
        }
        unclaimed = owners.keySet().stream().filter(goal -> owners.get(goal) == null)
                .map(goal -> entries.get(goal).getObjectiveId()).distinct().toList();
        Map<String, ICardEntryAccess> onCard = Map.copyOf(entries);

        // Bingo can take a goal off the card in the same tick as it is claimed, like in Replace Goals. The entry
        // from the last tick still says who got it.
        lastEntries.forEach((goal, entry) -> {
            if (!onCard.containsKey(goal)) {
                teams.keySet().stream().filter(entry::hasTeamAchieved).findFirst().ifPresent(team -> {
                    owners.put(goal, team);
                    entries.put(goal, entry);
                });
            }
        });
        lastEntries = onCard;

        if (!cardReported && !owners.isEmpty()) {
            cardReported = true;
            listener.cardReady(unclaimed);
        }
        List<GoalTracker.Claim> claims = tracker.update(owners, canLose);
        if (isReplacingGoals()) {
            tracker.keepOnly(onCard.keySet());
        }
        for (GoalTracker.Claim claim : claims) {
            UUID player = findPlayer(teams.get(claim.team()), entries.get(claim.goal()));
            listener.goalClaimed(new GoalClaim(player, nameOf(player), entries.get(claim.goal()).getObjectiveId(),
                    claim.team(), matchEnded, claim.stolenFrom(), null));
        }
    }

    /** Goals on the card that nobody has right now. */
    List<String> unclaimedGoals() {
        return unclaimed;
    }

    boolean isLockoutMode() {
        return api != null && api.getCards().getActiveCard().getOptions().isLockoutMode();
    }

    /** Teams only keep a goal while someone still has the item. */
    boolean isInventoryMode() {
        return api != null && api.getCards().getActiveCard().getOptions().isInventoryMode();
    }

    /** Goals are swapped for new ones as soon as they are scored. */
    boolean isReplacingGoals() {
        return api != null && api.getOptions().getWinCondition() instanceof BingoWinCondition.ReplaceGoals;
    }

    void saveTo(SavedMatch saved) {
        tracker.saveTo(saved);
    }

    void restoreFrom(SavedMatch saved) {
        tracker.restoreFrom(saved);
    }

    /** If teammates completed it in the same tick, prefers one who is online to make a pick. */
    private UUID findPlayer(IBingoTeam team, ICardEntryAccess entry) {
        UUID offline = null;
        for (UUID id : team.getPlayers()) {
            if (entry.hasPlayerAchieved(id)) {
                if (api.getServer().getPlayerList().getPlayer(id) != null) {
                    return id;
                }
                offline = id;
            }
        }
        return offline;
    }

    private String nameOf(UUID id) {
        if (id == null) {
            return "unknown";
        }
        ServerPlayer player = api.getServer().getPlayerList().getPlayer(id);
        return player == null ? id.toString() : player.getGameProfile().name();
    }
}
