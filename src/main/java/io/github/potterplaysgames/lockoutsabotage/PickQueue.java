package io.github.potterplaysgames.lockoutsabotage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Who has a pick waiting, what they were offered, and when it runs out.
 * Knows nothing about Minecraft, so it can be unit tested.
 */
public final class PickQueue {
    /** What the rest of the mod does when something happens to a pick. */
    public interface Handler {
        /** Rolls the handicap ids to choose from. Called when the pick reaches the front of the queue. */
        List<String> rollOptions(GoalClaim claim);

        /** Shows the choice to the player. */
        void offer(Offer offer, int queuedBehind);

        /** Carries out the sabotage. */
        void resolve(GoalClaim claim, String option, boolean chosenByPlayer);

        /** There was nothing left to offer, so the pick is lost. */
        void nothingToOffer(GoalClaim claim);

        /** The player has no more picks waiting. */
        void finished(UUID player);
    }

    /** One set of options. The id stops a late key press from landing on the next offer. */
    public static final class Offer {
        private final int id;
        private final GoalClaim claim;
        private final List<String> options;
        private final int ticksTotal;
        private int ticksLeft;

        private Offer(int id, GoalClaim claim, List<String> options, int ticksLeft) {
            this.id = id;
            this.claim = claim;
            this.options = List.copyOf(options);
            this.ticksTotal = ticksLeft;
            this.ticksLeft = ticksLeft;
        }

        public int id() {
            return id;
        }

        public GoalClaim claim() {
            return claim;
        }

        public List<String> options() {
            return options;
        }

        public int ticksLeft() {
            return ticksLeft;
        }

        public int ticksTotal() {
            return ticksTotal;
        }
    }

    private int ticksToChoose;
    private final RandomGenerator random;
    private final Handler handler;
    private final Map<UUID, Offer> current = new HashMap<>();
    private final Map<UUID, Deque<GoalClaim>> waiting = new HashMap<>();
    private int nextId = 1;

    public PickQueue(int ticksToChoose, RandomGenerator random, Handler handler) {
        this.ticksToChoose = ticksToChoose;
        this.random = random;
        this.handler = handler;
    }

    /** Changes the time limit. A choice that is already on screen keeps its old one. */
    public void setTicksToChoose(int ticksToChoose) {
        this.ticksToChoose = ticksToChoose;
    }

    /** Gives a player a pick, now or after the ones they already have. */
    public void add(GoalClaim claim) {
        waiting.computeIfAbsent(claim.player(), id -> new ArrayDeque<>()).add(claim);
        Offer offer = current.get(claim.player());
        if (offer == null) {
            showNext(claim.player());
        } else {
            handler.offer(offer, waiting.get(claim.player()).size()); // refresh the queue count
        }
    }

    /**
     * Gives a player a follow-up to the pick being resolved, ahead of any others they have waiting.
     * Only call this from {@link Handler#resolve}, for a pick the player made: it is shown right after.
     */
    public void addFollowUp(GoalClaim claim) {
        waiting.computeIfAbsent(claim.player(), id -> new ArrayDeque<>()).addFirst(claim);
    }

    /** Resolves a pick at random straight away, for players who are not there to choose. */
    public void resolveRandomly(GoalClaim claim) {
        List<String> options = handler.rollOptions(claim);
        if (options.isEmpty()) {
            handler.nothingToOffer(claim);
        } else {
            handler.resolve(claim, randomOption(options), false);
        }
    }

    /** @return false if the player has no such offer or the option does not exist */
    public boolean choose(UUID player, int offerId, int option) {
        Offer offer = current.get(player);
        if (offer == null || offer.id != offerId || option < 0 || option >= offer.options.size()) {
            return false;
        }
        finish(offer, offer.options.get(option), true);
        return true;
    }

    public void tick() {
        for (Offer offer : new ArrayList<>(current.values())) {
            if (--offer.ticksLeft <= 0) {
                finish(offer, randomOption(offer.options), false);
            }
        }
    }

    /** Leaving counts as a timeout, for the current pick and any behind it. */
    public void disconnect(UUID player) {
        Offer offer = current.remove(player);
        Deque<GoalClaim> rest = waiting.remove(player);
        if (offer != null) {
            handler.resolve(offer.claim, randomOption(offer.options), false);
        }
        if (rest != null) {
            rest.forEach(this::resolveRandomly);
        }
    }

    /** Drops every pick without resolving it. */
    public void clear() {
        List<UUID> players = List.copyOf(current.keySet());
        current.clear();
        waiting.clear();
        players.forEach(handler::finished);
    }

    /** Never a gamble or a cure that nobody asked for, unless that is all there is. */
    private String randomOption(List<String> options) {
        List<String> normal = options.stream().filter(option -> !SpecialPicks.isSpecial(option)).toList();
        List<String> from = normal.isEmpty() ? options : normal;
        return from.get(random.nextInt(from.size()));
    }

    private void finish(Offer offer, String option, boolean chosenByPlayer) {
        current.remove(offer.claim.player());
        handler.resolve(offer.claim, option, chosenByPlayer);
        showNext(offer.claim.player());
    }

    private void showNext(UUID player) {
        Deque<GoalClaim> queue = waiting.get(player);
        while (queue != null && !queue.isEmpty()) {
            GoalClaim claim = queue.remove();
            List<String> options = handler.rollOptions(claim);
            if (options.isEmpty()) {
                handler.nothingToOffer(claim);
                continue;
            }
            Offer offer = new Offer(nextId++, claim, options, ticksToChoose);
            current.put(player, offer);
            handler.offer(offer, queue.size());
            return;
        }
        waiting.remove(player);
        handler.finished(player);
    }
}
