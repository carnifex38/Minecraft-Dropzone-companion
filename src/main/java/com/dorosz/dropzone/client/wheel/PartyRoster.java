package com.dorosz.dropzone.client.wheel;

import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

public final class PartyRoster {
    private PartyRoster() {}

    public static List<Integer> select(Collection<Integer> followerIds, Collection<Integer> heldIds, int capacity) {
        TreeSet<Integer> chosen = new TreeSet<>();
        addInIdOrderUpToCapacity(chosen, followerIds, capacity);
        addInIdOrderUpToCapacity(chosen, heldIds, capacity);
        return List.copyOf(chosen);
    }

    private static void addInIdOrderUpToCapacity(TreeSet<Integer> chosen, Collection<Integer> candidates, int capacity) {
        for (int entityId : new TreeSet<>(candidates)) {
            if (chosen.size() < capacity) {
                chosen.add(entityId);
            }
        }
    }
}
