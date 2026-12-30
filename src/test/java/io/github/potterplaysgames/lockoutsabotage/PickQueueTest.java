package io.github.potterplaysgames.lockoutsabotage;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PickQueueTest {
    private static final int TICKS = 5;
    private static final UUID ALICE = new UUID(0, 1);
    private static final UUID BOB = new UUID(0, 2);

    /** Records what the queue asked for, as readable lines. */
    private final List<String> log = new ArrayList<>();
    private final List<PickQueue.Offer> offers = new ArrayList<>();
    private final List<String> resolved = new ArrayList<>();
    private List<String> options = List.of("blind", "mute", "short");

    private boolean followUp;

    private final PickQueue queue = new PickQueue(TICKS, new Random(1), new PickQueue.Handler() {
        @Override
        public List<String> rollOptions(GoalClaim claim) {
            return options;
        }

        @Override
        public void offer(PickQueue.Offer offer, int queuedBehind) {
            offers.add(offer);
            log.add("offer " + offer.claim().goal() + " +" + queuedBehind);
        }

        @Override
        public void resolve(GoalClaim claim, String option, boolean chosenByPlayer) {
            assertTrue(options.contains(option));
            resolved.add(option);
            log.add((chosenByPlayer ? "chose " + option : "random") + " for " + claim.goal());
            if (followUp) {
                followUp = false;
                followUpWith(claim(claim.player(), claim.goal() + " again"));
            }
        }

        @Override
        public void nothingToOffer(GoalClaim claim) {
            log.add("nothing for " + claim.goal());
        }

        @Override
        public void finished(UUID player) {
            log.add("finished");
        }
    });

    private void followUpWith(GoalClaim claim) {
        queue.addFollowUp(claim);
    }

    private static GoalClaim claim(UUID player, String goal) {
        return new GoalClaim(player, "name", goal, "red", false);
    }

    private int lastOfferId() {
        return offers.getLast().id();
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            queue.tick();
        }
    }

    @Test
    void choosingResolvesThatOption() {
        queue.add(claim(ALICE, "egg"));
        assertTrue(queue.choose(ALICE, lastOfferId(), 1));
        assertEquals(List.of("offer egg +0", "chose mute for egg", "finished"), log);
    }

    @Test
    void timeoutPicksAtRandomOnTheLastTick() {
        queue.add(claim(ALICE, "egg"));
        tick(TICKS - 1);
        assertEquals(List.of("offer egg +0"), log);
        tick(1);
        assertEquals(List.of("offer egg +0", "random for egg", "finished"), log);
        tick(TICKS);
        assertEquals(3, log.size());
    }

    @Test
    void secondGoalWaitsAndThenGetsItsFullTime() {
        queue.add(claim(ALICE, "egg"));
        tick(3);
        queue.add(claim(ALICE, "bed"));
        assertEquals(TICKS - 3, offers.getLast().ticksLeft());
        assertTrue(queue.choose(ALICE, lastOfferId(), 0));
        assertEquals(List.of("offer egg +0", "offer egg +1", "chose blind for egg", "offer bed +0"), log);
        assertEquals(TICKS, offers.getLast().ticksLeft());
    }

    @Test
    void rejectsPicksThatAreNotOnOffer() {
        assertFalse(queue.choose(ALICE, 1, 0));
        queue.add(claim(ALICE, "egg"));
        int id = lastOfferId();
        assertFalse(queue.choose(ALICE, id, 3));
        assertFalse(queue.choose(ALICE, id, -1));
        assertFalse(queue.choose(ALICE, id + 1, 0));
        assertFalse(queue.choose(BOB, id, 0));
        assertTrue(queue.choose(ALICE, id, 0));
        assertFalse(queue.choose(ALICE, id, 0));
    }

    @Test
    void latePressDoesNotLandOnTheNextOffer() {
        queue.add(claim(ALICE, "egg"));
        queue.add(claim(ALICE, "bed"));
        int first = lastOfferId();
        tick(TICKS);
        assertFalse(queue.choose(ALICE, first, 0));
    }

    @Test
    void disconnectingResolvesEverythingWaiting() {
        queue.add(claim(ALICE, "egg"));
        queue.add(claim(ALICE, "bed"));
        log.clear();
        queue.disconnect(ALICE);
        assertEquals(List.of("random for egg", "random for bed"), log);
        tick(TICKS);
        assertEquals(2, log.size());
    }

    @Test
    void disconnectingWithNothingPendingDoesNothing() {
        queue.disconnect(ALICE);
        assertEquals(List.of(), log);
    }

    @Test
    void clearDropsPicksWithoutResolvingThem() {
        queue.add(claim(ALICE, "egg"));
        queue.add(claim(ALICE, "bed"));
        log.clear();
        queue.clear();
        tick(TICKS);
        assertEquals(List.of("finished"), log);
    }

    @Test
    void playersDoNotShareAQueue() {
        queue.add(claim(ALICE, "egg"));
        int alices = lastOfferId();
        queue.add(claim(BOB, "bed"));
        assertTrue(queue.choose(ALICE, alices, 0));
        assertTrue(queue.choose(BOB, lastOfferId(), 2));
    }

    @Test
    void skipsAPickWithNothingToOffer() {
        options = List.of();
        queue.add(claim(ALICE, "egg"));
        assertEquals(List.of("nothing for egg", "finished"), log);
    }

    @Test
    void timeoutNeverPicksASpecialChoice() {
        options = List.of("blind", SpecialPicks.MYSTERY_BOX, SpecialPicks.cure("mute"));
        for (int i = 0; i < 30; i++) {
            queue.resolveRandomly(claim(ALICE, "egg"));
            queue.add(claim(BOB, "bed"));
            tick(TICKS);
        }
        assertEquals(List.of("blind"), resolved.stream().distinct().toList());

        // Unless there is nothing else
        options = List.of(SpecialPicks.cure("mute"));
        queue.resolveRandomly(claim(ALICE, "egg"));
        assertEquals("mute", SpecialPicks.curedBy(resolved.getLast()));
    }

    @Test
    void specialChoicesCanBePicked() {
        options = List.of("blind", SpecialPicks.MYSTERY_BOX, SpecialPicks.cure("mute"));
        queue.add(claim(ALICE, "egg"));
        assertTrue(queue.choose(ALICE, lastOfferId(), 1));
        assertEquals(List.of(SpecialPicks.MYSTERY_BOX), resolved);
    }

    @Test
    void followUpIsShownBeforeOtherWaitingPicks() {
        followUp = true;
        queue.add(claim(ALICE, "egg"));
        queue.add(claim(ALICE, "bed"));
        int first = offers.getFirst().id();
        log.clear();
        assertTrue(queue.choose(ALICE, first, 0));
        assertEquals(List.of("chose blind for egg", "offer egg again +1"), log);
        assertEquals(TICKS, offers.getLast().ticksLeft());
        assertFalse(queue.choose(ALICE, first, 0));

        assertTrue(queue.choose(ALICE, lastOfferId(), 1));
        assertEquals("offer bed +0", log.getLast());
    }
}
