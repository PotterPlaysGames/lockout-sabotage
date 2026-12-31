package io.github.potterplaysgames.lockoutsabotage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Which chore each player has for each handicap, and how far they are. Free of Minecraft, for unit tests. */
public final class WorkLog {
    /** On Hard, a chore has to be done within this time. */
    public static final int HARD_TICKS = 10 * 60 * 20;

    public enum State {
        DOING,
        /** Ran out of time. The handicap stays. */
        TOO_LATE,
        /** Hard has no way out of this one. */
        INCURABLE
    }

    /** @param ticksLeft negative if there is no time limit. The other numbers are in the unit that players see. */
    public record Progress(String handicap, Chore chore, State state, int done, int goal, int ticksLeft) {
    }

    private static final class Job {
        final String handicap;
        State state;
        Chore chore;
        /** Set when it was given, so changing the difficulty does not change chores that players are doing. */
        WorkDifficulty difficulty;
        long steps;
        int ticksLeft;

        Job(String handicap, Chore chore, WorkDifficulty difficulty) {
            this.handicap = handicap;
            this.difficulty = difficulty;
            state = Chore.isCurable(handicap, difficulty) ? State.DOING : State.INCURABLE;
            start(chore);
        }

        void start(Chore chore) {
            this.chore = chore;
            steps = 0;
            ticksLeft = difficulty == WorkDifficulty.HARD ? HARD_TICKS : -1;
        }

        int goal() {
            return chore.goal(difficulty);
        }
    }

    private final Map<UUID, List<Job>> jobs = new HashMap<>();

    /** @param held everything the player has now, including the new one */
    public void add(UUID player, String handicap, Collection<String> held, WorkDifficulty difficulty) {
        List<Job> theirs = jobs.computeIfAbsent(player, id -> new ArrayList<>());
        theirs.removeIf(job -> job.handicap.equals(handicap) || !held.contains(job.handicap));
        // The new handicap can make an older chore impossible, so that one starts over with another
        for (Job job : theirs) {
            if (job.state == State.DOING && job.chore != Chore.ANYTHING_ELSE
                    && Chore.of(job.handicap, held) != job.chore) {
                job.start(Chore.ANYTHING_ELSE);
            }
        }
        theirs.add(new Job(handicap, Chore.of(handicap, held), difficulty));
    }

    /** @return the handicaps this finished the chore of. They are no longer in the log. */
    public List<String> progress(UUID player, Chore chore, int steps) {
        List<String> finished = new ArrayList<>();
        List<Job> theirs = jobs.getOrDefault(player, List.of());
        for (Job job : List.copyOf(theirs)) {
            if (job.state == State.DOING && job.chore == chore) {
                job.steps += steps;
                if (job.steps >= (long) job.goal() * chore.steps) {
                    finished.add(job.handicap);
                    theirs.remove(job);
                }
            }
        }
        return finished;
    }

    /** Only call this while the player is online. @return the handicaps they just ran out of time for */
    public List<String> passTime(UUID player, int ticks) {
        List<String> tooLate = new ArrayList<>();
        for (Job job : jobs.getOrDefault(player, List.of())) {
            if (job.state == State.DOING && job.ticksLeft >= 0) {
                job.ticksLeft = Math.max(0, job.ticksLeft - ticks);
                if (job.ticksLeft == 0) {
                    job.state = State.TOO_LATE;
                    tooLate.add(job.handicap);
                }
            }
        }
        return tooLate;
    }

    /** Forgets the chores of handicaps that went away some other way, such as by dying. */
    public void keepOnly(UUID player, Collection<String> held) {
        List<Job> theirs = jobs.get(player);
        if (theirs != null) {
            theirs.removeIf(job -> !held.contains(job.handicap));
            if (theirs.isEmpty()) {
                jobs.remove(player);
            }
        }
    }

    public List<Progress> of(UUID player) {
        return jobs.getOrDefault(player, List.of()).stream()
                .map(job -> new Progress(job.handicap, job.chore, job.state,
                        (int) (job.steps / job.chore.steps), job.goal(), job.ticksLeft))
                .toList();
    }

    public boolean isEmpty() {
        return jobs.isEmpty();
    }

    public void clear() {
        jobs.clear();
    }
}
