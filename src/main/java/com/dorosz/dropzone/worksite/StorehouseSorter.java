package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.homebase.AssignedStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public final class StorehouseSorter {
    private StorehouseSorter() {}

    public enum Outcome {
        NO_CONTAINERS,
        ALREADY_SORTED,
        SORTED,
        FAILED
    }

    public record Result(Outcome outcome, int items, int stacks, int containers) {
        static Result of(Outcome outcome) {
            return new Result(outcome, 0, 0, 0);
        }
    }

    public static Result sort(ServerLevel level, WorkSiteMarkerBlockEntity site) {
        List<Container> containers = containersInReadingOrder(level, site);
        if (containers.isEmpty()) {
            return Result.of(Outcome.NO_CONTAINERS);
        }
        return sort(containers, CreativeOrder.of(level));
    }

    public static Result sort(List<Container> containers, StoragePlanner.Catalog<StackKey> catalog) {
        List<Integer> sizes = new ArrayList<>();
        List<List<ItemStack>> before = new ArrayList<>();
        List<StoragePlanner.StackCount<StackKey>> stacks = new ArrayList<>();
        for (Container container : containers) {
            sizes.add(container.getContainerSize());
            List<ItemStack> snapshot = new ArrayList<>(container.getContainerSize());
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                snapshot.add(stack.copy());
                if (!stack.isEmpty()) {
                    stacks.add(new StoragePlanner.StackCount<>(StackKey.of(stack), stack.getCount()));
                }
            }
            before.add(snapshot);
        }

        Optional<StoragePlanner.Plan<StackKey>> plan = StoragePlanner.plan(sizes, stacks, catalog);
        if (plan.isEmpty()) {
            return Result.of(Outcome.FAILED);
        }
        List<List<ItemStack>> desired = emptyLayout(sizes);
        for (StoragePlanner.SlotAssignment<StackKey> assignment : plan.get().assignments()) {
            desired.get(assignment.container()).set(assignment.slot(), assignment.key().stackOf(assignment.count()));
        }
        if (!totals(before).equals(totals(desired)) || !everyStackIsAccepted(containers, desired)) {
            return Result.of(Outcome.FAILED);
        }

        List<Integer> changedContainers = new ArrayList<>();
        for (int index = 0; index < containers.size(); index++) {
            for (int slot = 0; slot < sizes.get(index); slot++) {
                if (!ItemStack.matches(before.get(index).get(slot), desired.get(index).get(slot))) {
                    changedContainers.add(index);
                    break;
                }
            }
        }
        StoragePlanner.Plan<StackKey> accepted = plan.get();
        if (changedContainers.isEmpty()) {
            return new Result(Outcome.ALREADY_SORTED, accepted.items(), accepted.stacks(), accepted.containersUsed());
        }
        try {
            for (int index : changedContainers) {
                writeLayout(containers.get(index), desired.get(index));
            }
        } catch (RuntimeException failure) {
            Dropzone.LOGGER.warn("[dropzone-sort] writing the sorted layout failed; putting every changed container back as it was", failure);
            for (int index : changedContainers) {
                writeLayout(containers.get(index), before.get(index));
            }
            return Result.of(Outcome.FAILED);
        }
        return new Result(Outcome.SORTED, accepted.items(), accepted.stacks(), accepted.containersUsed());
    }

    public static Component message(Result result) {
        return switch (result.outcome()) {
            case SORTED -> Component.translatable("dropzone.worksite.sort_storage.sorted", result.items(), result.stacks(), result.containers());
            case ALREADY_SORTED -> Component.translatable("dropzone.worksite.sort_storage.already_sorted");
            case NO_CONTAINERS -> Component.translatable("dropzone.worksite.sort_storage.no_containers");
            case FAILED -> Component.translatable("dropzone.worksite.sort_storage.failed");
        };
    }

    public static List<Container> containersInReadingOrder(ServerLevel level, WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        List<BlockPos> positions = new ArrayList<>(StorehouseGeometry.containerPositions(level, site));
        positions.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed()
                .thenComparingInt(pos -> distanceAlong(pos, forward))
                .thenComparingInt(pos -> distanceAlong(pos, side)));
        List<Container> containers = new ArrayList<>();
        for (BlockPos pos : positions) {
            AssignedStorage.resolveContainerAt(level, pos).ifPresent(containers::add);
        }
        return containers;
    }

    private static int distanceAlong(BlockPos pos, Direction direction) {
        return pos.getX() * direction.getStepX() + pos.getY() * direction.getStepY() + pos.getZ() * direction.getStepZ();
    }

    private static List<List<ItemStack>> emptyLayout(List<Integer> sizes) {
        List<List<ItemStack>> layout = new ArrayList<>();
        for (int size : sizes) {
            List<ItemStack> slots = new ArrayList<>(size);
            for (int slot = 0; slot < size; slot++) {
                slots.add(ItemStack.EMPTY);
            }
            layout.add(slots);
        }
        return layout;
    }

    private static Map<StackKey, Integer> totals(List<List<ItemStack>> layout) {
        Map<StackKey, Integer> totals = new HashMap<>();
        for (List<ItemStack> container : layout) {
            for (ItemStack stack : container) {
                if (!stack.isEmpty()) {
                    totals.merge(StackKey.of(stack), stack.getCount(), Integer::sum);
                }
            }
        }
        return totals;
    }

    private static boolean everyStackIsAccepted(List<Container> containers, List<List<ItemStack>> layout) {
        for (int index = 0; index < containers.size(); index++) {
            for (int slot = 0; slot < layout.get(index).size(); slot++) {
                ItemStack stack = layout.get(index).get(slot);
                if (!stack.isEmpty() && !containers.get(index).canPlaceItem(slot, stack)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void writeLayout(Container container, List<ItemStack> layout) {
        for (int slot = 0; slot < layout.size(); slot++) {
            container.setItem(slot, layout.get(slot).copy());
        }
        container.setChanged();
    }
}
