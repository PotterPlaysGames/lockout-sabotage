package io.github.potterplaysgames.lockoutsabotage;

import io.github.potterplaysgames.lockoutsabotage.network.ChangeSettingPayload;
import io.github.potterplaysgames.lockoutsabotage.network.ChoosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.ClosePayload;
import io.github.potterplaysgames.lockoutsabotage.network.ModesPayload;
import io.github.potterplaysgames.lockoutsabotage.network.OfferPayload;
import io.github.potterplaysgames.lockoutsabotage.network.SettingsPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** The rules of a sabotage match. Runs on the server thread only. */
final class SabotageMatch implements BingoLink.Listener, PickQueue.Handler, LobbyMenu.Host {
    private static final int TICKS_PER_SECOND = 20;
    /** One for each key. */
    private static final int MAX_TEAMS_SHOWN = 4;
    /** These do nothing without another team, or without anyone else at all. */
    private static final Set<String> NEED_OPPONENTS = Set.of("stage_fright", "oversharer", "live_commentary");
    private static final Set<String> NEED_COMPANY = Set.of("musical_chairs", "mute");

    private final SabotageConfig config;
    private final SabotagePool pool;
    private final BingoLink bingo = new BingoLink(this);
    private final Random random = new Random();
    private final PickQueue picks;
    private final PickPace pace;
    private final WorkItOff work;
    private final LobbyMenu lobby = new LobbyMenu(this);
    /** The goal that gives a bonus sabotage, or null if this match has none. */
    private String hiddenSquare;
    /** Whether the hidden square was decided, so a restart does not hide another one. */
    private boolean cardSeen;
    /** Handicaps that were sent in this match, for {@link Setting#SINGLE_USE}. */
    private final Set<String> used = new HashSet<>();
    /**
     * Whether there is only one player or team. They pick handicaps for themselves then. Decided when the match
     * starts, so it does not change when someone leaves.
     */
    private boolean alone;
    /** When alone in Inventory mode: squares whose loss has given a handicap. */
    private final Set<String> lostSquares = new HashSet<>();
    /** Sabotages that nobody was there for. */
    private final List<GoalClaim> waiting = new ArrayList<>();

    SabotageMatch(SabotageConfig config) {
        this.config = config;
        this.pool = new SabotagePool(config);
        this.picks = new PickQueue(config.secondsToChoose * TICKS_PER_SECOND, random, this);
        this.work = new WorkItOff(pool);
        this.pace = new PickPace(config.goalsPerSabotage, config.maxSabotagesPerTeam);
        for (String id : config.excludedHandicaps) {
            if (!pool.exists(id)) {
                LockoutSabotage.LOGGER.warn("excludedHandicaps has an unknown handicap id: {}", id);
            }
        }
        config.clashingHandicaps.stream().flatMap(List::stream).filter(id -> !pool.exists(id)).forEach(id ->
                LockoutSabotage.LOGGER.warn("clashingHandicaps has an unknown handicap id: {}", id));
    }

    void register() {
        bingo.register();
        lobby.register();
    }

    // --- From the bingo mod ---

    @Override
    public void matchStarted(MinecraftServer server) {
        picks.clear();
        pace.reset();
        work.clear(server);
        hiddenSquare = null;
        cardSeen = false;
        used.clear();
        lostSquares.clear();
        waiting.clear();
        alone = !bingo.hasSeveralTeams();
        save(server);
        if (!isActive()) {
            return;
        }
        if (alone) {
            explain(server, Setting.LINE_BONUS.isUseful(situation()) && config.lineBonus ? "alone.line_bonus" : "alone");
        } else if (!bingo.isLockoutMode()) {
            explain(server, Setting.LINE_BONUS.isUseful(situation()) && config.lineBonus ? "race.line_bonus" : "race");
        }
        // With both, goals are normally replaced before anyone can lose them
        if (bingo.isReplacingGoals()) {
            explain(server, "replace_goals");
        } else if (alone && bingo.isInventoryMode()) {
            if (config.stealing) {
                explain(server, "alone.inventory");
            }
        } else if (bingo.isInventoryMode() && bingo.isLockoutMode()) {
            explain(server, config.stealing ? "inventory" : "inventory.no_stealing");
        }
        if (isSecret()) {
            explain(server, "hidden_items");
        }
        if (isSingleUse()) {
            explain(server, "consume_items");
        }
        if (pool.isSyncOn() && !alone) {
            LockoutSabotage.LOGGER.error("Handicap's sync setting is ON, so every sabotage will also hit the sender");
            server.getPlayerList().broadcastSystemMessage(Component.translatable("lockoutsabotage.warning.sync")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
            playToAll(server, SoundEvents.WITHER_SPAWN);
        }
    }

    /** Whether this match has sabotages at all. */
    private boolean isActive() {
        return config.sabotages == WhenToPlay.ALWAYS || config.sabotages == WhenToPlay.WITH_OPPONENTS && !alone;
    }

    /** Whether teams are not told which handicap they get. */
    private boolean isSecret() {
        return config.secretHandicaps && bingo.isHiddenItemsMode();
    }

    /** Whether each handicap can only be sent once. */
    private boolean isSingleUse() {
        return config.singleUse && bingo.isConsumeItemsMode();
    }

    /** Tells everyone what one of Bingo's modes does to sabotages. */
    private static void explain(MinecraftServer server, String mode) {
        server.getPlayerList().broadcastSystemMessage(Component.translatable("lockoutsabotage.mode." + mode)
                .withStyle(ChatFormatting.GOLD), false);
    }

    @Override
    public void cardReady(List<String> unclaimedGoals) {
        if (cardSeen) {
            return;
        }
        cardSeen = true;
        hideSquare(unclaimedGoals);
    }

    private void hideSquare(List<String> unclaimedGoals) {
        if (config.hiddenSquareChance == 0 || unclaimedGoals.isEmpty() || !isActive()) {
            return;
        }
        if (random.nextInt(100) < config.hiddenSquareChance) {
            hiddenSquare = unclaimedGoals.get(random.nextInt(unclaimedGoals.size()));
        }
        // Not in the normal log, so whoever runs the server does not find out by accident
        LockoutSabotage.LOGGER.debug("Hidden square: {}", hiddenSquare);
        save(bingo.server());
        // Says the same whether there is one or not
        broadcast(Component.translatable(alone ? "lockoutsabotage.alone.hidden_square.hint"
                : "lockoutsabotage.hidden_square.hint").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public void goalClaimed(GoalClaim claim) {
        LockoutSabotage.LOGGER.info("Goal claimed: player={} goal={} team={} winning={}",
                claim.playerName(), claim.goal(), claim.team(), claim.endedMatch());
        if (claim.endedMatch() || !isActive()) {
            return;
        }
        if (claim.goal().equals(hiddenSquare) && config.hiddenSquareChance > 0) {
            hiddenSquare = null;
            LockoutSabotage.LOGGER.info("{} found the hidden square", claim.playerName());
            broadcast(Component.translatable(alone ? "lockoutsabotage.alone.hidden_square.found"
                    : "lockoutsabotage.hidden_square.found", sender(claim)).withStyle(ChatFormatting.LIGHT_PURPLE));
            playToAll(bingo.server(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value());
            if (alone) {
                List<ServerPlayer> team = bingo.playersOn(claim.team());
                pool.heldByAny(team).forEach(handicap -> team.forEach(player -> pool.cure(player, handicap)));
            } else {
                givePick(claim); // a bonus, so it does not count towards the limit
            }
            if (config.hiddenSquareReturns && bingo.isReplacingGoals()) {
                hideSquare(bingo.unclaimedGoals());
            }
        }
        ServerPlayer player = claim.player() == null ? null : online(claim.player());
        if (claim.stolenFrom() != null && config.stealing && !alone) {
            if (pace.earnNow(claim.team())) {
                LockoutSabotage.LOGGER.info("{} stole a square from {}", claim.playerName(), claim.stolenFrom());
                broadcast(Component.translatable("lockoutsabotage.stolen", sender(claim),
                        bingo.teamName(claim.stolenFrom())).withStyle(ChatFormatting.GOLD));
                startPick(claim.withTarget(claim.stolenFrom()));
            } else if (player != null) {
                player.sendOverlayMessage(Component.translatable("lockoutsabotage.pace.limit"));
            }
            save(bingo.server());
            return;
        }
        int goalsLeft = pace.goalCompleted(claim.team());
        if (goalsLeft != 0) {
            if (player != null) {
                String texts = alone ? "lockoutsabotage.alone.pace." : "lockoutsabotage.pace.";
                player.sendOverlayMessage(goalsLeft == PickPace.LIMIT_REACHED ? Component.translatable(texts + "limit")
                        : Component.translatable(texts + "goals_left", goalsLeft));
            }
            save(bingo.server());
            return;
        }
        givePick(claim);
        save(bingo.server());
    }

    @Override
    public void lineFinished(GoalClaim claim) {
        LockoutSabotage.LOGGER.info("Line finished: player={} line={} team={} winning={}",
                claim.playerName(), claim.goal(), claim.team(), claim.endedMatch());
        if (claim.endedMatch() || !isActive() || !config.lineBonus) {
            return;
        }
        if (alone) {
            cureForLine(claim);
        } else if (!bingo.isLockoutMode()) {
            broadcast(Component.translatable("lockoutsabotage.line_bonus", bingo.teamName(claim.team()))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            givePick(claim); // a bonus, so it does not count towards the limit
        }
        save(bingo.server());
    }

    /** When alone, a line takes away one handicap instead. */
    private void cureForLine(GoalClaim claim) {
        List<ServerPlayer> team = bingo.playersOn(claim.team());
        List<String> curable = pool.heldByAny(team);
        Component who = claim.player() == null ? bingo.teamName(claim.team()) : sender(claim);
        if (curable.isEmpty()) {
            broadcast(Component.translatable("lockoutsabotage.alone.line.nothing", who));
            return;
        }
        String handicap = curable.get(random.nextInt(curable.size()));
        team.forEach(player -> pool.cure(player, handicap));
        LockoutSabotage.LOGGER.info("Cured by a line: team={} handicap={}", claim.team(), handicap);
        broadcast(Component.translatable("lockoutsabotage.alone.line", who,
                pool.name(handicap).copy().withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
        playToAll(bingo.server(), SoundEvents.PLAYER_LEVELUP);
    }

    /** When alone, there is nobody to steal a square, so losing it is what hurts. Once for each square. */
    @Override
    public void goalsLost(String team, List<String> goals) {
        List<ServerPlayer> players = bingo.playersOn(team);
        if (!alone || !isActive() || !config.stealing || players.isEmpty()) {
            return;
        }
        // Dying loses everything at once, and that should not give a handicap for each square
        if (lostSquares.addAll(goals) && pace.earnNow(team)) {
            shuffledHandicaps(players).stream().findFirst().ifPresent(handicap -> {
                List<ServerPlayer> victims = giveToAll(players, handicap);
                LockoutSabotage.LOGGER.info("Lost squares: team={} goals={} handicap={}", team, goals, handicap);
                broadcastHit(victims, hidden -> Component.translatable("lockoutsabotage.alone.lost_square",
                        displayNames(victims), hidden ? SabotagePool.unknownName() : handicapName(handicap)));
                playToAll(bingo.server(), SoundEvents.WITHER_SPAWN);
            });
        }
        save(bingo.server());
    }

    // --- Sabotages that nobody is there for wait until someone is ---

    private boolean canHitSomeone(GoalClaim claim) {
        return !(alone ? bingo.playersOn(claim.team()) : bingo.rivalsOf(claim).keySet()).isEmpty();
    }

    private void hold(GoalClaim claim) {
        LockoutSabotage.LOGGER.info("Nobody to sabotage, so this waits: from={}", claim.playerName());
        waiting.add(claim);
        ServerPlayer player = claim.player() == null ? null : online(claim.player());
        if (player != null) {
            player.sendSystemMessage(Component.translatable("lockoutsabotage.waiting").withStyle(ChatFormatting.GOLD));
        }
        save(bingo.server());
    }

    private void releaseWaiting() {
        List<GoalClaim> ready = waiting.stream().filter(this::canHitSomeone).toList();
        if (ready.isEmpty()) {
            return;
        }
        waiting.removeAll(ready);
        for (GoalClaim claim : ready) {
            if (claim.target() == null) {
                givePick(claim);
            } else {
                startPick(claim);
            }
        }
        save(bingo.server());
    }

    private void givePick(GoalClaim earned) {
        if (!canHitSomeone(earned)) {
            hold(earned);
            return;
        }
        startPick(alone ? earned : earned.withTarget(config.target.choose(bingo.rivalsOf(earned), random)));
    }

    private void startPick(GoalClaim claim) {
        if (!canHitSomeone(claim)) {
            hold(claim);
        } else if (claim.player() == null || online(claim.player()) == null) {
            picks.resolveRandomly(claim);
        } else {
            picks.add(claim);
        }
    }

    @Override
    public void matchEnded(MinecraftServer server) {
        picks.clear();
        hiddenSquare = null;
        used.clear();
        lostSquares.clear();
        waiting.clear();
        pace.reset();
        serverStopping(server);
    }

    // --- Restarts. Bingo carries on with its match, so the sabotage count has to as well ---

    void serverStarted(MinecraftServer server) {
        SavedMatch saved = SavedMatch.load(saveFile(server));
        pace.restoreFrom(saved);
        bingo.restoreFrom(saved);
        cardSeen = saved.cardSeen;
        hiddenSquare = saved.hiddenSquare;
        used.clear();
        used.addAll(saved.used);
        alone = saved.alone;
        lostSquares.clear();
        lostSquares.addAll(saved.lostSquares);
        waiting.clear();
        waiting.addAll(saved.waiting);
        pool.removeLeftovers(server, saved);
        save(server);
    }

    /** Lifts every sabotage, but keeps the count. */
    void serverStopping(MinecraftServer server) {
        lobby.clear();
        picks.clear();
        work.clear(server);
        pool.removeAllGiven(server);
        save(server);
    }

    private void save(MinecraftServer server) {
        SavedMatch saved = new SavedMatch();
        pace.saveTo(saved);
        bingo.saveTo(saved);
        pool.saveTo(saved);
        saved.cardSeen = cardSeen;
        saved.hiddenSquare = hiddenSquare;
        saved.used = new HashSet<>(used);
        saved.alone = alone;
        saved.lostSquares = new HashSet<>(lostSquares);
        saved.waiting = new ArrayList<>(waiting);
        saved.save(saveFile(server));
    }

    private static Path saveFile(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(LockoutSabotage.MOD_ID + ".json");
    }

    // --- From players and the server ---

    void tick(MinecraftServer server) {
        picks.tick();
        if (!waiting.isEmpty() && bingo.isPlaying() && server.getTickCount() % TICKS_PER_SECOND == 0) {
            releaseWaiting();
        }
        pool.tick(server);
        work.tick(server);
        lobby.tick(server);
    }

    void choose(ServerPlayer player, ChoosePayload choice) {
        if (!picks.choose(player.getUUID(), choice.offerId(), choice.option())) {
            LockoutSabotage.LOGGER.debug("Ignored a late or invalid pick from {}", player.getUUID());
        }
    }

    void usedBlock(ServerPlayer player, BlockPos pos) {
        pool.usedBlock(player, pos);
    }

    void playerDied(ServerPlayer player) {
        pool.playerDied(player);
    }

    void playerRespawned(ServerPlayer player) {
        pool.playerRespawned(player);
    }

    void playerLeft(UUID player) {
        picks.disconnect(player);
        pool.playerLeft(player);
        work.playerLeft(player);
    }

    // --- From the settings screen ---

    void sendSettings(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, SettingsPayload.TYPE)) {
            return;
        }
        if (ServerPlayNetworking.canSend(player, ModesPayload.TYPE)) {
            ServerPlayNetworking.send(player, new ModesPayload(modes()));
        }
        List<Integer> values = Arrays.stream(Setting.values()).map(setting -> setting.get(config)).toList();
        ServerPlayNetworking.send(player, new SettingsPayload(
                pool.mayChangeSettings(player), pool.isStackingOn(), bingo.isInventoryMode(),
                bingo.isReplacingGoals(), values, handicaps()));
    }

    /** Takes effect straight away, even in the middle of a match. */
    void changeSetting(ServerPlayer player, ChangeSettingPayload change) {
        if (!pool.mayChangeSettings(player) || !apply(change)) {
            LockoutSabotage.LOGGER.warn("Ignored a settings change from {}: {} = {}",
                    player.getGameProfile().name(), change.key(), change.value());
            sendSettings(player); // puts their screen back to what is really set
            return;
        }
        config.save();
        if (config.escape != Escape.WORK_IT_OFF) {
            work.clear(player.level().getServer());
        }
        if (!isActive()) {
            turnOff(player.level().getServer());
        }
        picks.setTicksToChoose(config.secondsToChoose * TICKS_PER_SECOND);
        pace.change(config.goalsPerSabotage, config.maxSabotagesPerTeam);
        LockoutSabotage.LOGGER.info("{} changed a setting: {} = {}",
                player.getGameProfile().name(), change.key(), change.value());
        // Someone else may have the screen open too
        player.level().getServer().getPlayerList().getPlayers().forEach(this::sendSettings);
    }

    /** If this happens in the middle of a match, everyone is freed as well. */
    private void turnOff(MinecraftServer server) {
        picks.clear();
        waiting.clear();
        work.clear(server);
        pool.removeAllGiven(server);
        save(server);
    }

    private boolean apply(ChangeSettingPayload change) {
        if (change.key().equals(ChangeSettingPayload.RESET)) {
            config.resetToDefaults();
            return true;
        }
        Setting setting = Setting.byId(change.key());
        if (setting != null) {
            return setting.isUseful(situation()) && setting.set(config, change.value());
        }
        if (!pool.exists(change.key())) {
            return false;
        }
        config.setOffered(change.key(), change.value() != 0);
        return true;
    }

    // --- For the menu in Bingo's lobby ---

    private BingoModes modes() {
        return new BingoModes(bingo.isLockoutMode(), bingo.isHiddenItemsMode(), bingo.isConsumeItemsMode(),
                bingo.isPlaying() ? alone : !bingo.hasSeveralTeams());
    }

    @Override
    public int value(Setting setting) {
        return setting.get(config);
    }

    @Override
    public Setting.Situation situation() {
        return new Setting.Situation(config.choices, config.hiddenSquareChance,
                !config.excludedHandicaps.contains(Setting.VAMPIRE), pool.isStackingOn(),
                modes(), bingo.isInventoryMode(), bingo.isReplacingGoals(), config.escape == Escape.WORK_IT_OFF);
    }

    /** Every handicap there is, and whether it can be picked. */
    @Override
    public List<SettingsPayload.Choice> handicaps() {
        return pool.all().stream()
                .map(id -> new SettingsPayload.Choice(id, pool.name(id), pool.description(id),
                        !config.excludedHandicaps.contains(id), !pool.isEnabled(id)))
                .toList();
    }

    @Override
    public boolean mayChangeSettings(ServerPlayer player) {
        return pool.mayChangeSettings(player);
    }

    @Override
    public void change(ServerPlayer player, String key, int value) {
        changeSetting(player, new ChangeSettingPayload(key, value));
    }

    // --- From the pick queue ---

    @Override
    public List<String> rollOptions(GoalClaim claim) {
        if (mustChooseTeam(claim)) {
            Map<String, Integer> rivals = bingo.rivalsOf(claim);
            // If there are too many teams to show, these are the ones worth stopping
            return rivals.keySet().stream()
                    .sorted(Comparator.comparing(rivals::get, Comparator.reverseOrder()))
                    .limit(MAX_TEAMS_SHOWN)
                    .map(SpecialPicks::team)
                    .toList();
        }
        List<String> handicaps = shuffledHandicaps(opponentsOf(claim));
        List<String> options = new ArrayList<>(handicaps.subList(0, Math.min(config.choices, handicaps.size())));
        // With a single choice there would be nothing else to pick
        if (config.mysteryBox && options.size() > 1) {
            options.set(options.size() - 1, SpecialPicks.MYSTERY_BOX);
        }
        // When alone, everyone would pick the cure every time. Lines and the hidden square cure them instead.
        if (config.escape == Escape.CURE && !alone) {
            List<String> curable = pool.heldByAny(bingo.playersOn(claim.team()));
            if (!curable.isEmpty()) {
                options.add(SpecialPicks.cure(curable.get(random.nextInt(curable.size()))));
            }
        }
        return options;
    }

    private List<String> shuffledHandicaps(List<ServerPlayer> victims) {
        List<String> usable = pool.usableAgainst(victims);
        usable.removeIf(this::isUsedUp);
        if (alone) {
            usable.removeAll(NEED_OPPONENTS);
            if (victims.size() == 1) {
                usable.removeAll(NEED_COMPANY);
            }
        }
        Collections.shuffle(usable, random);
        return usable;
    }

    private boolean isUsedUp(String handicap) {
        return isSingleUse() && used.contains(handicap);
    }

    private OfferPayload.Option describe(GoalClaim claim, String option) {
        String team = SpecialPicks.teamIn(option);
        if (team != null) {
            return new OfferPayload.Option(bingo.teamName(team), Component.translatable("lockoutsabotage.team.desc",
                    bingo.rivalsOf(claim).getOrDefault(team, 0), String.join(", ", names(bingo.playersOn(team)))));
        }
        if (option.equals(SpecialPicks.MYSTERY_BOX)) {
            return new OfferPayload.Option(
                    Component.translatable("lockoutsabotage.mystery_box.name").withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable(alone ? "lockoutsabotage.alone.mystery_box.desc" : "lockoutsabotage.mystery_box.desc"));
        }
        String cured = SpecialPicks.curedBy(option);
        if (cured != null) {
            boolean secret = bingo.playersOn(claim.team()).stream().anyMatch(player -> pool.isSecret(player, cured));
            return new OfferPayload.Option(
                    Component.translatable("lockoutsabotage.cure.name").withStyle(ChatFormatting.GREEN),
                    Component.translatable("lockoutsabotage.cure.desc",
                            secret ? SabotagePool.unknownName() : pool.name(cured)));
        }
        if (alone && isSecret()) {
            return new OfferPayload.Option(SabotagePool.unknownName(),
                    Component.translatable("lockoutsabotage.alone.secret.desc"));
        }
        return new OfferPayload.Option(pool.name(option), pool.description(option));
    }

    @Override
    public void offer(PickQueue.Offer offer, int queuedBehind) {
        ServerPlayer player = online(offer.claim().player());
        if (player == null) {
            return;
        }
        if (!ServerPlayNetworking.canSend(player, OfferPayload.TYPE)) {
            player.sendSystemMessage(Component.literal(
                    "Lockout Sabotage is not installed on your game, so your sabotage will be picked at random."));
            return;
        }
        List<OfferPayload.Option> options = offer.options().stream().map(option -> describe(offer.claim(), option)).toList();
        ServerPlayNetworking.send(player, new OfferPayload(
                offer.id(), offer.ticksLeft(), offer.ticksTotal(), queuedBehind,
                panelTitle(offer.claim()), options));
    }

    @Override
    public void resolve(GoalClaim claim, String picked, boolean chosenByPlayer) {
        String team = SpecialPicks.teamIn(picked);
        if (SpecialPicks.curedBy(picked) == null && !canHitSomeone(claim)) {
            hold(claim); // they left while it was being picked
        } else if (team != null) {
            GoalClaim aimed = claim.withTarget(team);
            if (chosenByPlayer) {
                picks.addFollowUp(aimed);
            } else {
                picks.resolveRandomly(aimed);
            }
        } else if (picked.equals(SpecialPicks.MYSTERY_BOX)) {
            openMysteryBox(claim);
        } else if (SpecialPicks.curedBy(picked) != null) {
            cure(claim, SpecialPicks.curedBy(picked));
        } else {
            sabotage(claim, picked, chosenByPlayer);
        }
    }

    private void sabotage(GoalClaim claim, String picked, boolean chosenByPlayer) {
        List<ServerPlayer> opponents = opponentsOf(claim);
        String handicap = picked;
        if (isUsedUp(picked) || opponents.stream().noneMatch(opponent -> pool.canGive(opponent, picked))) {
            // Another sabotage landed while this one was being picked, so swap it instead of wasting it
            handicap = shuffledHandicaps(opponents).stream().findFirst().orElse(picked);
            if (isUsedUp(handicap)) {
                nothingToOffer(claim);
                return;
            }
        }
        List<ServerPlayer> victims = giveToAll(opponents, handicap);
        LockoutSabotage.LOGGER.info("Sabotage: from={} handicap={} chosen={} victims={}", claim.playerName(), handicap,
                chosenByPlayer, names(victims));
        if (victims.isEmpty()) {
            broadcast(Component.translatable("lockoutsabotage.sabotage.missed", sender(claim), handicapName(handicap)));
            return;
        }
        Component name = handicapName(handicap);
        String text = (!alone ? "lockoutsabotage.sabotage"
                : opponents.size() > 1 ? "lockoutsabotage.alone.sabotage.team" : "lockoutsabotage.alone.sabotage")
                + (chosenByPlayer ? "" : ".random");
        broadcastHit(opponents, hidden -> Component.translatable(text, sender(claim), displayNames(victims), hidden ? SabotagePool.unknownName() : name));
        playToAll(bingo.server(), SoundEvents.WITHER_SPAWN);
    }

    /**
     * When alone, it is nothing or two handicaps at once.
     * Otherwise, one in four backfires, one in four is a normal sabotage, and the other two give two handicaps at once.
     */
    private void openMysteryBox(GoalClaim claim) {
        int roll = random.nextInt(4);
        if (alone && roll < 2) {
            LockoutSabotage.LOGGER.info("Mystery box: from={} nothing", claim.playerName());
            broadcast(Component.translatable("lockoutsabotage.alone.mystery_box.nothing", sender(claim)));
            playToAll(bingo.server(), SoundEvents.PLAYER_LEVELUP);
            return;
        }
        ServerPlayer opener = online(claim.player());
        if (roll == 0 && opener != null) {
            String handicap = shuffledHandicaps(List.of(opener)).stream().findFirst().orElse(null);
            if (handicap != null && give(opener, handicap)) {
                LockoutSabotage.LOGGER.info("Mystery box: from={} backfired with {}", claim.playerName(), handicap);
                broadcastHit(bingo.playersOn(claim.team()), hidden -> Component.translatable(
                        "lockoutsabotage.mystery_box.backfired",
                        sender(claim), hidden ? SabotagePool.unknownName() : handicapName(handicap)));
                playToAll(bingo.server(), SoundEvents.WITHER_SPAWN);
                return;
            }
        }
        // With stacking off, a second handicap would only replace the first
        int amount = roll >= 2 && pool.isStackingOn() ? 2 : 1;
        List<ServerPlayer> opponents = opponentsOf(claim);
        Set<ServerPlayer> victims = new LinkedHashSet<>();
        List<Component> given = new ArrayList<>();
        for (int i = 0; i < amount; i++) {
            // Looks again each time, because the first one can clash with others
            String handicap = shuffledHandicaps(opponents).stream().findFirst().orElse(null);
            List<ServerPlayer> hit = handicap == null ? List.of() : giveToAll(opponents, handicap);
            if (!hit.isEmpty()) {
                victims.addAll(hit);
                given.add(handicapName(handicap));
            }
        }
        LockoutSabotage.LOGGER.info("Mystery box: from={} handicaps={} victims={}", claim.playerName(),
                given.stream().map(Component::getString).toList(), names(victims));
        if (given.isEmpty()) {
            broadcast(Component.translatable("lockoutsabotage.mystery_box.empty", sender(claim)));
            return;
        }
        broadcastHit(opponents, hidden -> Component.translatable("lockoutsabotage.mystery_box.hit",
                sender(claim), displayNames(victims),
                ComponentUtils.formatList(given, part -> hidden ? SabotagePool.unknownName() : part)));
        playToAll(bingo.server(), SoundEvents.WITHER_SPAWN);
    }

    private void cure(GoalClaim claim, String picked) {
        List<ServerPlayer> team = bingo.playersOn(claim.team());
        List<String> curable = pool.heldByAny(team);
        if (curable.isEmpty()) {
            // It went away while they were choosing, so do not waste the pick
            shuffledHandicaps(opponentsOf(claim)).stream().findFirst()
                    .ifPresentOrElse(handicap -> sabotage(claim, handicap, false), () -> nothingToOffer(claim));
            return;
        }
        String handicap = curable.contains(picked) ? picked : curable.get(random.nextInt(curable.size()));
        team.forEach(player -> pool.cure(player, handicap));
        LockoutSabotage.LOGGER.info("Cure: from={} handicap={}", claim.playerName(), handicap);
        broadcast(Component.translatable("lockoutsabotage.cure", sender(claim),
                pool.name(handicap).copy().withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
        playToAll(bingo.server(), SoundEvents.PLAYER_LEVELUP);
    }

    private boolean give(ServerPlayer player, String handicap) {
        if (!pool.give(player, handicap, isSecret())) {
            return false;
        }
        used.add(handicap);
        if (config.escape == Escape.WORK_IT_OFF) {
            work.add(player, handicap, config.workDifficulty);
        }
        save(bingo.server());
        return true;
    }

    /** @return the players who got it */
    private List<ServerPlayer> giveToAll(List<ServerPlayer> players, String handicap) {
        List<ServerPlayer> victims = new ArrayList<>();
        for (ServerPlayer player : players) {
            if (give(player, handicap)) {
                victims.add(player);
            }
        }
        return victims;
    }

    @Override
    public void nothingToOffer(GoalClaim claim) {
        LockoutSabotage.LOGGER.info("No handicaps left to offer {}", claim.playerName());
        ServerPlayer player = claim.player() == null ? null : online(claim.player());
        if (player != null) {
            player.sendSystemMessage(Component.translatable(alone ? "lockoutsabotage.alone.nothing_left"
                    : "lockoutsabotage.nothing_left"));
        }
    }

    @Override
    public void finished(UUID id) {
        ServerPlayer player = online(id);
        if (player != null && ServerPlayNetworking.canSend(player, ClosePayload.TYPE)) {
            ServerPlayNetworking.send(player, ClosePayload.INSTANCE);
        }
    }

    private boolean mustChooseTeam(GoalClaim claim) {
        return !alone && Target.UNDECIDED.equals(claim.target()) && bingo.rivalsOf(claim).size() > 1;
    }

    /** @return the one team this hits, or null for every other team */
    private String targetOf(GoalClaim claim) {
        Set<String> rivals = bingo.rivalsOf(claim).keySet();
        if (claim.target() == null || rivals.contains(claim.target())) {
            return claim.target();
        }
        // That whole team has left since, or there is only one left to choose from
        return rivals.stream().findFirst().orElse(null);
    }

    /** Everyone this hits. When alone, that is the player's own team. */
    private List<ServerPlayer> opponentsOf(GoalClaim claim) {
        if (alone) {
            return bingo.playersOn(claim.team());
        }
        String target = targetOf(claim);
        Collection<String> teams = target == null ? bingo.rivalsOf(claim).keySet() : List.of(target);
        return teams.stream()
                .flatMap(team -> bingo.playersOn(team).stream())
                // The sender could have switched teams since
                .filter(player -> !player.getUUID().equals(claim.player()))
                .toList();
    }

    /** Says who will be hit, if there is more than one other team. */
    private Component panelTitle(GoalClaim claim) {
        if (alone) {
            return Component.translatable("lockoutsabotage.alone.panel.title");
        }
        if (bingo.rivalsOf(claim).size() <= 1) {
            return Component.translatable("lockoutsabotage.panel.title");
        }
        if (mustChooseTeam(claim)) {
            return Component.translatable("lockoutsabotage.panel.title.choose_team");
        }
        String target = targetOf(claim);
        return target == null ? Component.translatable("lockoutsabotage.panel.title.all")
                : Component.translatable("lockoutsabotage.panel.title.team", bingo.teamName(target));
    }

    private static Component sender(GoalClaim claim) {
        return Component.literal(claim.playerName()).withStyle(ChatFormatting.YELLOW);
    }

    private Component handicapName(String id) {
        return pool.name(id).copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    private static Component displayNames(Collection<ServerPlayer> players) {
        return ComponentUtils.formatList(players, ServerPlayer::getDisplayName);
    }

    private static List<String> names(Collection<ServerPlayer> players) {
        return players.stream().map(player -> player.getGameProfile().name()).toList();
    }

    private void broadcast(Component message) {
        bingo.server().getPlayerList().broadcastSystemMessage(message, false);
    }

    /**
     * @param hit     the team that got the handicap, which may not be allowed to know what it is
     * @param message makes the message, with the name of the handicap hidden or not
     */
    private void broadcastHit(List<ServerPlayer> hit, Function<Boolean, Component> message) {
        for (ServerPlayer player : bingo.server().getPlayerList().getPlayers()) {
            player.sendSystemMessage(message.apply(isSecret() && hit.contains(player)));
        }
    }

    private ServerPlayer online(UUID id) {
        MinecraftServer server = bingo.server();
        return server == null ? null : server.getPlayerList().getPlayer(id);
    }

    /** Plays a sound at each player's own position, so distance does not make it quieter. */
    private void playToAll(MinecraftServer server, SoundEvent sound) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                    SoundSource.MASTER, player.getX(), player.getEyeY(), player.getZ(), 1, 1, random.nextLong()));
        }
    }
}
