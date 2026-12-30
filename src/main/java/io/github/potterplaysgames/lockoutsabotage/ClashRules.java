package io.github.potterplaysgames.lockoutsabotage;

import java.util.Collection;
import java.util.List;

/**
 * Groups of handicaps that are too much together. Nobody should have two from the same group.
 * Knows nothing about Minecraft, so it can be unit tested.
 */
public final class ClashRules {
    private final List<List<String>> groups;

    public ClashRules(List<List<String>> groups) {
        this.groups = groups;
    }

    /** @return true if someone who already has these handicaps should not get this one too */
    public boolean clashes(Collection<String> has, String id) {
        return groups.stream().anyMatch(group -> group.contains(id)
                && has.stream().anyMatch(other -> !other.equals(id) && group.contains(other)));
    }
}
