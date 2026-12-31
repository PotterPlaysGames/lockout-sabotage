package io.github.potterplaysgames.lockoutsabotage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** Which task each player has for each handicap, and how far they are. Free of Minecraft, for unit tests. */
public final class WorkLog {
    /** Both numbers are in the unit that players see. */
    public record Progress(String handicap, WorkTask task, int done, int goal) {
    }

    private static final class Job {
        final String handicap;
        WorkTask task;
        /** Set when it was given, so changing the difficulty does not change tasks that players are doing. */
        int goal;
        long steps;

        Job(String handicap) {
            this.handicap = handicap;
        }

        void start(WorkTask task, WorkDifficulty difficulty) {
            this.task = task;
            goal = task.goal(difficulty);
            steps = 0;
        }
    }

    private final Map<UUID, List<Job>> jobs = new HashMap<>();
    private final RandomGenerator random;

    public WorkLog(RandomGenerator random) {
        this.random = random;
    }

    /** @param held everything the player has now, including the new one */
    public void add(UUID player, String handicap, Collection<String> held, WorkDifficulty difficulty) {
        List<Job> theirs = jobs.computeIfAbsent(player, id -> new ArrayList<>());
        theirs.removeIf(job -> job.handicap.equals(handicap) || !held.contains(job.handicap));
        // The new handicap can make an older task impossible, so that one starts over with another
        for (Job job : theirs) {
            if (!job.task.suits(held, WorkDifficulty.HARD)) { // has every task, so this only looks at handicaps
                job.start(pickTask(theirs, held, difficulty), difficulty);
            }
        }
        Job added = new Job(handicap);
        added.start(pickTask(theirs, held, difficulty), difficulty);
        theirs.add(added);
    }

    /** Prefers a task they are not already doing. */
    private WorkTask pickTask(List<Job> theirs, Collection<String> held, WorkDifficulty difficulty) {
        List<WorkTask> suited = Arrays.stream(WorkTask.values()).filter(task -> task.suits(held, difficulty)).toList();
        List<WorkTask> unused = suited.stream()
                .filter(task -> theirs.stream().noneMatch(job -> job.task == task)).toList();
        List<WorkTask> options = unused.isEmpty() ? suited : unused;
        return options.get(random.nextInt(options.size()));
    }

    /** @return the handicaps this finished the task of. They are no longer in the log. */
    public List<String> progress(UUID player, WorkTask task, int steps) {
        List<String> finished = new ArrayList<>();
        List<Job> theirs = jobs.getOrDefault(player, List.of());
        for (Job job : List.copyOf(theirs)) {
            if (job.task == task) {
                job.steps += steps;
                if (job.steps >= (long) job.goal * task.steps) {
                    finished.add(job.handicap);
                    theirs.remove(job);
                }
            }
        }
        return finished;
    }

    /** Forgets the tasks of handicaps that went away some other way, such as by dying. */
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
                .map(job -> new Progress(job.handicap, job.task, (int) (job.steps / job.task.steps), job.goal))
                .toList();
    }

    public boolean isEmpty() {
        return jobs.isEmpty();
    }

    public void clear() {
        jobs.clear();
    }
}
