package com.dorosz.dropzone.worksite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.worksite.StoragePlanner.Plan;
import com.dorosz.dropzone.worksite.StoragePlanner.SlotAssignment;
import com.dorosz.dropzone.worksite.StoragePlanner.StackCount;

class StoragePlannerTest {
    private static final class TestCatalog implements StoragePlanner.Catalog<String> {
        private final Map<String, Integer> maxStacks = new HashMap<>();
        private final Map<String, Integer> groups = new HashMap<>();
        private final Map<String, Integer> positions = new HashMap<>();
        private final Map<String, String> names = new HashMap<>();

        TestCatalog item(String key, int group, int position, int maxStack) {
            this.maxStacks.put(key, maxStack);
            this.groups.put(key, group);
            this.positions.put(key, position);
            return this;
        }

        @Override
        public int maxStack(String key) {
            return this.maxStacks.getOrDefault(key, 64);
        }

        @Override
        public int group(String key) {
            return this.groups.getOrDefault(key, 99);
        }

        @Override
        public int position(String key) {
            return this.positions.getOrDefault(key, 0);
        }

        TestCatalog named(String key, String name) {
            this.names.put(key, name);
            return this;
        }

        @Override
        public String name(String key) {
            return this.names.getOrDefault(key, key);
        }
    }

    private static Plan<String> planned(List<Integer> sizes, List<StackCount<String>> stacks, TestCatalog catalog) {
        Optional<Plan<String>> plan = StoragePlanner.plan(sizes, stacks, catalog);
        assertTrue(plan.isPresent(), "the stacks should fit");
        return plan.get();
    }

    private static SlotAssignment<String> assignmentFor(Plan<String> plan, String key, int nth) {
        return plan.assignments().stream().filter(a -> a.key().equals(key)).sorted(Comparator.comparingInt((SlotAssignment<String> a) -> a.container()).thenComparingInt(a -> a.slot())).toList().get(nth);
    }

    private static Map<String, Integer> totalsOf(Plan<String> plan) {
        Map<String, Integer> totals = new HashMap<>();
        for (SlotAssignment<String> assignment : plan.assignments()) {
            totals.merge(assignment.key(), assignment.count(), Integer::sum);
        }
        return totals;
    }

    @Test
    void partialStacksOfTheSameKeyMergeIntoOne() {
        TestCatalog catalog = new TestCatalog().item("cobblestone", 0, 0, 64);
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("cobblestone", 10), new StackCount<>("cobblestone", 20)), catalog);
        assertEquals(1, plan.assignments().size());
        assertEquals(30, plan.assignments().get(0).count());
    }

    @Test
    void aTotalIsSplitIntoFullStacksThenOneRemainder() {
        TestCatalog catalog = new TestCatalog().item("cobblestone", 0, 0, 64);
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("cobblestone", 150)), catalog);
        assertEquals(List.of(64, 64, 22), plan.assignments().stream().map(SlotAssignment::count).toList());
        assertEquals(150, plan.items());
        assertEquals(3, plan.stacks());
    }

    @Test
    void itemsThatStackToOneStaySeparateStacks() {
        TestCatalog catalog = new TestCatalog().item("iron_pickaxe", 0, 0, 1);
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("iron_pickaxe", 3)), catalog);
        assertEquals(3, plan.assignments().size());
        assertTrue(plan.assignments().stream().allMatch(a -> a.count() == 1));
    }

    @Test
    void stacksAreOrderedByGroupThenPositionThenName() {
        TestCatalog catalog = new TestCatalog()
                .item("oak_planks", 0, 10, 64)
                .item("oak_stairs", 0, 11, 64)
                .item("iron_pickaxe", 5, 0, 1)
                .item("apple", 8, 0, 64);
        Plan<String> plan = planned(
                List.of(27),
                List.of(new StackCount<>("apple", 3), new StackCount<>("iron_pickaxe", 1), new StackCount<>("oak_stairs", 5), new StackCount<>("oak_planks", 5)),
                catalog
        );
        assertEquals(List.of("oak_planks", "oak_stairs", "iron_pickaxe", "apple"), plan.assignments().stream().map(SlotAssignment::key).toList());
    }

    @Test
    void creativePositionBeatsAlphabeticalOrderInsideAGroup() {
        TestCatalog catalog = new TestCatalog().item("zinc_block", 0, 0, 64).item("apple_block", 0, 1, 64);
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("apple_block", 1), new StackCount<>("zinc_block", 1)), catalog);
        assertEquals(List.of("zinc_block", "apple_block"), plan.assignments().stream().map(SlotAssignment::key).toList());
    }

    @Test
    void itemsInNoGroupGoLastAlphabetically() {
        TestCatalog catalog = new TestCatalog().item("stone", 0, 0, 64);
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("zzz_mod_item", 1), new StackCount<>("aaa_mod_item", 1), new StackCount<>("stone", 1)), catalog);
        assertEquals(List.of("stone", "aaa_mod_item", "zzz_mod_item"), plan.assignments().stream().map(SlotAssignment::key).toList());
    }

    @Test
    void keysThatTieKeepTheOrderTheyWereFirstSeenIn() {
        TestCatalog catalog = new TestCatalog()
                .item("book_variant_b", 0, 0, 1).named("book_variant_b", "enchanted_book")
                .item("book_variant_a", 0, 0, 1).named("book_variant_a", "enchanted_book");
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("book_variant_b", 1), new StackCount<>("book_variant_a", 1)), catalog);
        assertEquals(List.of("book_variant_b", "book_variant_a"), plan.assignments().stream().map(SlotAssignment::key).toList());
    }

    @Test
    void aNewGroupStartsInAFreshContainerWhenThereIsSpareRoom() {
        TestCatalog catalog = new TestCatalog().item("stone", 0, 0, 64).item("apple", 1, 0, 64);
        Plan<String> plan = planned(List.of(4, 4, 4), List.of(new StackCount<>("stone", 1), new StackCount<>("apple", 1)), catalog);
        assertEquals(0, assignmentFor(plan, "stone", 0).container());
        assertEquals(1, assignmentFor(plan, "apple", 0).container());
        assertEquals(0, assignmentFor(plan, "apple", 0).slot());
        assertEquals(2, plan.containersUsed());
    }

    @Test
    void groupsPackTightlyWhenThereIsNoSpareRoom() {
        TestCatalog catalog = new TestCatalog().item("a", 0, 0, 64).item("b", 1, 0, 64).item("c", 2, 0, 64).item("d", 3, 0, 64);
        Plan<String> plan = planned(
                List.of(2, 2),
                List.of(new StackCount<>("a", 1), new StackCount<>("b", 1), new StackCount<>("c", 1), new StackCount<>("d", 1)),
                catalog
        );
        assertEquals(0, assignmentFor(plan, "a", 0).container());
        assertEquals(1, assignmentFor(plan, "b", 0).slot());
        assertEquals(1, assignmentFor(plan, "c", 0).container());
        assertEquals(0, assignmentFor(plan, "c", 0).slot());
    }

    @Test
    void spareRoomIsSpentOnAGapOnlyWhenTheWholeGapFitsInIt() {
        TestCatalog catalog = new TestCatalog().item("a", 0, 0, 64).item("b", 1, 0, 1);
        Plan<String> plan = planned(List.of(3, 3), List.of(new StackCount<>("a", 1), new StackCount<>("b", 4)), catalog);
        assertEquals(0, assignmentFor(plan, "b", 0).container());
        assertEquals(1, assignmentFor(plan, "b", 0).slot());
        assertEquals(1, assignmentFor(plan, "b", 3).container());
        assertEquals(1, assignmentFor(plan, "b", 3).slot());
    }

    @Test
    void spareRoomStartsEachGroupInItsOwnContainerInTurn() {
        TestCatalog catalog = new TestCatalog().item("a", 0, 0, 64).item("b", 1, 0, 64).item("c", 2, 0, 64);
        Plan<String> plan = planned(List.of(3, 3, 3), List.of(new StackCount<>("a", 1), new StackCount<>("b", 1), new StackCount<>("c", 1)), catalog);
        assertEquals(0, assignmentFor(plan, "a", 0).container());
        assertEquals(1, assignmentFor(plan, "b", 0).container());
        assertEquals(2, assignmentFor(plan, "c", 0).container());
        assertEquals(3, plan.containersUsed());
    }

    @Test
    void aGroupLargerThanOneContainerSpillsIntoTheNextOne() {
        TestCatalog catalog = new TestCatalog().item("stone", 0, 0, 1).item("apple", 1, 0, 64);
        Plan<String> plan = planned(List.of(3, 3, 3), List.of(new StackCount<>("stone", 4), new StackCount<>("apple", 1)), catalog);
        assertEquals(1, assignmentFor(plan, "stone", 3).container());
        assertEquals(0, assignmentFor(plan, "stone", 3).slot());
        assertEquals(2, assignmentFor(plan, "apple", 0).container());
    }

    @Test
    void nothingIsPlannedWhenTheStacksCannotFit() {
        TestCatalog catalog = new TestCatalog().item("cobblestone", 0, 0, 64);
        assertTrue(StoragePlanner.plan(List.of(1), List.of(new StackCount<>("cobblestone", 100)), catalog).isEmpty());
        assertTrue(StoragePlanner.plan(List.of(), List.of(new StackCount<>("cobblestone", 1)), catalog).isEmpty());
    }

    @Test
    void anEmptyInputGivesAnEmptyPlan() {
        Plan<String> plan = planned(List.of(27, 54), List.of(), new TestCatalog());
        assertTrue(plan.assignments().isEmpty());
        assertEquals(0, plan.items());
        assertEquals(0, plan.containersUsed());
    }

    @Test
    void nonPositiveCountsAreIgnored() {
        Plan<String> plan = planned(List.of(27), List.of(new StackCount<>("stone", 0), new StackCount<>("dirt", -5), new StackCount<>("apple", 2)), new TestCatalog());
        assertEquals(List.of("apple"), plan.assignments().stream().map(SlotAssignment::key).toList());
    }

    @Test
    void everyItemIsKeptAndNoSlotIsUsedTwice() {
        Random random = new Random(12345);
        String[] keys = {"stone", "dirt", "oak_planks", "oak_stairs", "iron_pickaxe", "apple", "bread", "mod_a", "mod_b", "arrow"};
        TestCatalog catalog = new TestCatalog()
                .item("stone", 0, 0, 64).item("dirt", 0, 1, 64).item("oak_planks", 0, 2, 64).item("oak_stairs", 0, 3, 64)
                .item("iron_pickaxe", 1, 0, 1).item("apple", 2, 0, 64).item("bread", 2, 1, 64).item("arrow", 3, 0, 64);
        for (int round = 0; round < 200; round++) {
            List<Integer> sizes = new ArrayList<>();
            int containers = 1 + random.nextInt(6);
            for (int i = 0; i < containers; i++) {
                sizes.add(random.nextBoolean() ? 27 : 54);
            }
            List<StackCount<String>> stacks = new ArrayList<>();
            Map<String, Integer> expected = new HashMap<>();
            for (int i = 0; i < random.nextInt(60); i++) {
                String key = keys[random.nextInt(keys.length)];
                int count = 1 + random.nextInt(key.equals("iron_pickaxe") ? 1 : 64);
                stacks.add(new StackCount<>(key, count));
                expected.merge(key, count, Integer::sum);
            }
            Optional<Plan<String>> plan = StoragePlanner.plan(sizes, stacks, catalog);
            if (plan.isEmpty()) {
                continue;
            }
            assertEquals(expected, totalsOf(plan.get()), "round " + round);
            long distinctSlots = plan.get().assignments().stream().map(a -> a.container() + ":" + a.slot()).distinct().count();
            assertEquals(plan.get().assignments().size(), distinctSlots, "round " + round);
            for (SlotAssignment<String> assignment : plan.get().assignments()) {
                assertTrue(assignment.slot() >= 0 && assignment.slot() < sizes.get(assignment.container()), "round " + round);
                assertTrue(assignment.count() >= 1 && assignment.count() <= catalog.maxStack(assignment.key()), "round " + round);
            }
        }
    }

    @Test
    void sortingAnAlreadySortedLayoutChangesNothing() {
        Random random = new Random(777);
        String[] keys = {"stone", "dirt", "oak_planks", "iron_pickaxe", "apple", "bread", "mod_a", "arrow"};
        TestCatalog catalog = new TestCatalog()
                .item("stone", 0, 0, 64).item("dirt", 0, 1, 64).item("oak_planks", 0, 2, 64)
                .item("iron_pickaxe", 1, 0, 1).item("apple", 2, 0, 64).item("bread", 2, 1, 64).item("arrow", 3, 0, 64);
        for (int round = 0; round < 100; round++) {
            List<Integer> sizes = List.of(27, 27, 54, 27);
            List<StackCount<String>> stacks = new ArrayList<>();
            for (int i = 0; i < 1 + random.nextInt(40); i++) {
                String key = keys[random.nextInt(keys.length)];
                stacks.add(new StackCount<>(key, 1 + random.nextInt(key.equals("iron_pickaxe") ? 1 : 64)));
            }
            Plan<String> first = planned(sizes, stacks, catalog);
            List<StackCount<String>> layout = first.assignments().stream()
                    .sorted(Comparator.comparingInt((SlotAssignment<String> a) -> a.container()).thenComparingInt(a -> a.slot()))
                    .map(a -> new StackCount<>(a.key(), a.count()))
                    .toList();
            Plan<String> second = planned(sizes, layout, catalog);
            assertEquals(first.assignments(), second.assignments(), "round " + round);
        }
    }
}
