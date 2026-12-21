package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class StoragePlanner {
    private StoragePlanner() {}

    public interface Catalog<K> {
        int maxStack(K key);

        int group(K key);

        int position(K key);

        String name(K key);
    }

    public record StackCount<K>(K key, int count) {}

    public record SlotAssignment<K>(int container, int slot, K key, int count) {}

    public record Plan<K>(List<SlotAssignment<K>> assignments, int items, int stacks, int containersUsed) {}

    public static <K> Optional<Plan<K>> plan(List<Integer> containerSizes, List<StackCount<K>> stacks, Catalog<K> catalog) {
        Map<K, Integer> totals = new LinkedHashMap<>();
        for (StackCount<K> stack : stacks) {
            if (stack.count() > 0) {
                totals.merge(stack.key(), stack.count(), Integer::sum);
            }
        }
        List<K> ordered = new ArrayList<>(totals.keySet());
        ordered.sort(Comparator.<K>comparingInt(catalog::group).thenComparingInt(catalog::position).thenComparing(catalog::name));

        int capacity = 0;
        int[] containerStarts = new int[containerSizes.size()];
        for (int container = 0; container < containerSizes.size(); container++) {
            containerStarts[container] = capacity;
            capacity += containerSizes.get(container);
        }
        int totalStacks = 0;
        for (K key : ordered) {
            totalStacks += stacksNeeded(totals.get(key), catalog.maxStack(key));
        }
        if (totalStacks > capacity) {
            return Optional.empty();
        }

        int spareSlots = capacity - totalStacks;
        int cursor = 0;
        int items = 0;
        Integer previousGroup = null;
        List<SlotAssignment<K>> assignments = new ArrayList<>();
        for (K key : ordered) {
            int group = catalog.group(key);
            if (previousGroup != null && group != previousGroup) {
                int gap = slotsToNextContainer(containerStarts, capacity, cursor);
                if (gap > 0 && gap <= spareSlots) {
                    cursor += gap;
                    spareSlots -= gap;
                }
            }
            previousGroup = group;
            int remaining = totals.get(key);
            int maxStack = Math.max(1, catalog.maxStack(key));
            while (remaining > 0) {
                int moved = Math.min(remaining, maxStack);
                int container = containerOf(containerStarts, cursor);
                assignments.add(new SlotAssignment<>(container, cursor - containerStarts[container], key, moved));
                remaining -= moved;
                items += moved;
                cursor++;
            }
        }
        int containersUsed = (int) assignments.stream().map(SlotAssignment::container).distinct().count();
        return Optional.of(new Plan<>(List.copyOf(assignments), items, assignments.size(), containersUsed));
    }

    private static int stacksNeeded(int count, int maxStack) {
        int size = Math.max(1, maxStack);
        return (count + size - 1) / size;
    }

    private static int slotsToNextContainer(int[] containerStarts, int capacity, int cursor) {
        for (int start : containerStarts) {
            if (start == cursor) {
                return 0;
            }
            if (start > cursor) {
                return start - cursor;
            }
        }
        return capacity - cursor;
    }

    private static int containerOf(int[] containerStarts, int cursor) {
        int container = 0;
        for (int index = 0; index < containerStarts.length; index++) {
            if (containerStarts[index] <= cursor) {
                container = index;
            }
        }
        return container;
    }
}
