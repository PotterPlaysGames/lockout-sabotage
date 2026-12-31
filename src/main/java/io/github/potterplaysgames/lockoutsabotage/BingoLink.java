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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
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

        /** Without Lockout every team can get a goal, but only the first one is reported. */
        void goalClaimed(GoalClaim claim);

        /** Only for the first team to finish each line. */
        void lineFinished(GoalClaim claim);

        /** Only in Inventory mode. Dying can lose several at once. */
        void goalsLost(String team, List<String> goals);

        void matchEnded(MinecraftServer server);
    }

    private static final int CARD_SIZE = 5;
    private static final int LINES = 2 * CARD_SIZE + 2;

    private final Listener listener;
    private final Random random = new Random();
    private final GoalTracker tracker = new GoalTracker();
    /** The same, but for whole lines. */
    private final GoalTracker lineTracker = new GoalTracker();
    /** What was on the card at the last check. */
    private Map<String, ICardEntryAccess> lastEntries = Map.of();
    /** Each team's card at the last check. */
    private Map<String, ICard> lastCards = Map.of();
    /** Which teams had which goals at the last check. */
    private Set<String> lastAchieved = Set.of();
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
            forgetCards();
        });
        BingoEvents.GAME_STARTED.register(event -> {
            tracker.reset();
            lineTracker.reset();
            forgetCards();
            listener.matchStarted(api.getServer());
        });
        BingoEvents.GAME_ENDED.register(event -> {
            // The winning goal ends the match before the end-of-tick check, so look once more.
            checkCards(true);
            tracker.reset();
            lineTracker.reset();
            listener.matchEnded(api.getServer());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (isPlaying()) {
                checkCards(false);
            }
        });
    }

    private void forgetCards() {
        lastEntries = Map.of();
        lastCards = Map.of();
        lastAchieved = Set.of();
        cardReported = false;
    }

    /** @return the running server, or null before it has started */
    MinecraftServer server() {
        return api == null ? null : api.getServer();
    }

    boolean isPlaying() {
        return api != null && api.getGame().getStatus() == BingoGameStatus.PLAYING;
    }

    /** False for a player or a team playing alone. */
    boolean hasSeveralTeams() {
        int teams = 0;
        for (IBingoTeam team : api.getTeams()) {
            teams += team.getPlayers().isEmpty() ? 0 : 1;
        }
        return teams > 1;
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

        Map<String, List<String>> holders = new LinkedHashMap<>();
        Map<String, List<String>> lineHolders = new LinkedHashMap<>();
        Map<String, ICard> cards = new HashMap<>();
        Set<String> achieved = new HashSet<>();
        Map<String, ICardEntryAccess> entries = new LinkedHashMap<>();
        Map<String, IBingoTeam> teams = new LinkedHashMap<>();
        boolean canLose = false;
        for (IBingoTeam team : api.getTeams()) {
            ICard card = api.getCards().getTeamCard(team.getId());
            if (card == null) {
                continue;
            }
            // Without Lockout, losing a goal does not give it to anyone else, so there is nothing to steal
            canLose |= card.getOptions().isInventoryMode() && card.getOptions().isLockoutMode();
            teams.put(team.getId(), team);
            cards.put(team.getId(), card);
            for (ICardEntryAccess entry : card.entries()) {
                String goal = goalKey(card, entry);
                entries.put(goal, entry);
                List<String> teamsWithGoal = holders.computeIfAbsent(goal, key -> new ArrayList<>());
                if (entry.hasTeamAchieved(team.getId())) {
                    teamsWithGoal.add(team.getId());
                    achieved.add(goal + team.getId());
                }
            }
            findLines(team.getId(), card, lineHolders);
            ICard lastCard = lastCards.get(team.getId());
            if (lastCard != null && !lastCard.getId().equals(card.getId())) {
                // A line can finish a card, and then the team has the next card already
                findLines(team.getId(), lastCard, lineHolders);
            }
        }
        unclaimed = holders.keySet().stream().filter(goal -> holders.get(goal).isEmpty())
                .map(goal -> entries.get(goal).getObjectiveId()).distinct().toList();
        Map<String, ICardEntryAccess> onCard = Map.copyOf(entries);

        // Bingo can take a goal off the card in the same tick as it is claimed, like in Replace Goals. The entry
        // from the last tick still says who got it.
        lastEntries.forEach((goal, entry) -> {
            if (!onCard.containsKey(goal)) {
                List<String> teamsWithGoal = teams.keySet().stream().filter(entry::hasTeamAchieved).toList();
                if (!teamsWithGoal.isEmpty()) {
                    holders.put(goal, teamsWithGoal);
                    entries.put(goal, entry);
                }
            }
        });
        lastEntries = onCard;

        if (!cardReported && !holders.isEmpty()) {
            cardReported = true;
            listener.cardReady(unclaimed);
        }
        List<GoalTracker.Claim> claims = tracker.update(pickOne(holders), canLose);
        if (isReplacingGoals()) {
            tracker.keepOnly(onCard.keySet());
        }
        for (GoalTracker.Claim claim : claims) {
            UUID player = findPlayer(teams.get(claim.team()), entries.get(claim.goal()));
            listener.goalClaimed(new GoalClaim(player, nameOf(player), entries.get(claim.goal()).getObjectiveId(),
                    claim.team(), matchEnded, claim.stolenFrom(), null));
        }
        for (GoalTracker.Claim claim : lineTracker.update(pickOne(lineHolders), false)) {
            IBingoTeam team = teams.get(claim.team());
            UUID player = findFinisher(team, claim.goal(), cards.get(claim.team()));
            listener.lineFinished(new GoalClaim(player, nameOf(player), claim.goal(), claim.team(), matchEnded));
        }
        if (!matchEnded && isInventoryMode()) {
            for (String team : teams.keySet()) {
                List<String> lost = onCard.keySet().stream()
                        .filter(goal -> lastAchieved.contains(goal + team) && !achieved.contains(goal + team))
                        .map(goal -> onCard.get(goal).getObjectiveId()).toList();
                if (!lost.isEmpty()) {
                    listener.goalsLost(team, lost);
                }
            }
        }
        lastCards = cards;
        lastAchieved = achieved;
    }

    private static String goalKey(ICard card, ICardEntryAccess entry) {
        return card.getId() + "/" + entry.getObjectiveId();
    }

    /** If several teams got something in the same tick, nobody was first, so it is up to chance. */
    private Map<String, String> pickOne(Map<String, List<String>> holders) {
        Map<String, String> owners = new LinkedHashMap<>();
        holders.forEach((goal, teams) ->
                owners.put(goal, teams.isEmpty() ? null : teams.get(random.nextInt(teams.size()))));
        return owners;
    }

    // --- Lines. The rows come first, then the columns and the two diagonals ---

    /** Adds every line of the card, and the team to the ones it has finished. */
    private static void findLines(String team, ICard card, Map<String, List<String>> lineHolders) {
        for (int line = 0; line < LINES; line++) {
            List<String> teamsWithLine = lineHolders.computeIfAbsent(lineKey(card, line), key -> new ArrayList<>());
            if (entriesOf(card, line).stream().allMatch(entry -> entry != null && entry.hasTeamAchieved(team))) {
                teamsWithLine.add(team);
            }
        }
    }

    private static String lineKey(ICard card, int line) {
        return card.getId() + "/line" + line;
    }

    private static List<ICardEntryAccess> entriesOf(ICard card, int line) {
        List<ICardEntryAccess> entries = new ArrayList<>(); // can have nulls in it
        for (int i = 0; i < CARD_SIZE; i++) {
            if (line < CARD_SIZE) {
                entries.add(card.objective(i, line));
            } else if (line < 2 * CARD_SIZE) {
                entries.add(card.objective(line - CARD_SIZE, i));
            } else {
                entries.add(card.objective(i, line == 2 * CARD_SIZE ? i : CARD_SIZE - 1 - i));
            }
        }
        return entries;
    }

    /** Who got the goal that finished this line. */
    private UUID findFinisher(IBingoTeam team, String lineKey, ICard card) {
        ICard lastCard = lastCards.get(team.getId());
        for (ICard candidate : lastCard == null ? List.of(card) : List.of(card, lastCard)) {
            for (int line = 0; line < LINES; line++) {
                if (!lineKey(candidate, line).equals(lineKey)) {
                    continue;
                }
                for (ICardEntryAccess entry : entriesOf(candidate, line)) {
                    UUID player = lastAchieved.contains(goalKey(candidate, entry) + team.getId())
                            ? null : findPlayer(team, entry);
                    if (player != null) {
                        return player;
                    }
                }
            }
        }
        return null;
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

    /** Players cannot see an item on the card until they find it. */
    boolean isHiddenItemsMode() {
        return api != null && api.getCards().getActiveCard().getOptions().isHiddenItemsMode();
    }

    /** Getting a goal uses up the item. */
    boolean isConsumeItemsMode() {
        return api != null && api.getCards().getActiveCard().getOptions().isConsumeItemsMode();
    }

    /** Goals are swapped for new ones as soon as they are scored. */
    boolean isReplacingGoals() {
        return api != null && api.getOptions().getWinCondition() instanceof BingoWinCondition.ReplaceGoals;
    }

    void saveTo(SavedMatch saved) {
        saved.squares = tracker.save();
        saved.lines = lineTracker.save();
    }

    void restoreFrom(SavedMatch saved) {
        tracker.restore(saved.squares);
        lineTracker.restore(saved.lines);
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
