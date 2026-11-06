package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;

import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class StaircaseMaterials {
    private StaircaseMaterials() {}

    public static Optional<Block> selectMaterial(Container container, int fromSlot, int toSlotExclusive) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = fromSlot; slot < toSlotExclusive; slot++) {
            stacks.add(container.getItem(slot));
        }
        return selectMaterial(stacks);
    }

    private static Optional<Block> selectMaterial(List<ItemStack> stacks) {
        if (countOf(stacks, Items.COBBLESTONE) > 0) {
            return Optional.of(Blocks.COBBLESTONE);
        }
        Map<Block, Integer> totals = new HashMap<>();
        for (ItemStack stack : stacks) {
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
                continue;
            }
            Block block = blockItem.getBlock();
            if (!isPlaceableSolidMaterial(block)) {
                continue;
            }
            totals.merge(block, stack.getCount(), Integer::sum);
        }
        return totals.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    public static boolean containsMaterial(Container container) {
        return selectMaterial(container, 0, container.getContainerSize()).isPresent();
    }

    public static Optional<Block> selectMaterial(CompanionEntity companion) {
        return selectMaterial(AssignedStorage.cargoStacks(companion));
    }

    private static int countOf(List<ItemStack> stacks, Item item) {
        int total = 0;
        for (ItemStack stack : stacks) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static boolean isPlaceableSolidMaterial(Block block) {
        BlockState state = block.defaultBlockState();
        if (state.isAir() || !state.getFluidState().isEmpty() || !state.canOcclude()) {
            return false;
        }
        if (block instanceof EntityBlock) {
            return false;
        }
        return !(block instanceof FallingBlock);
    }
}
