package com.dorosz.dropzone.worksite;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;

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

/**
 * Picks and classifies the block a companion builds a Branch site's spiral staircase out of.
 * Deliberately its own file rather than folded into {@link com.dorosz.dropzone.homebase.AssignedStorage},
 * which stays a generic container utility with no staircase-specific knowledge.
 */
public final class StaircaseMaterials {
    private StaircaseMaterials() {}

    /**
     * Cobblestone first (the settled default); otherwise whichever other placeable solid block the
     * range holds the most of. Fixed for an entire build run once chosen - only re-selected when
     * cargo runs out entirely - so a single staircase never ends up a patchwork of whatever was
     * picked up along the way.
     */
    public static Optional<Block> selectMaterial(Container container, int fromSlot, int toSlotExclusive) {
        if (countOf(container, fromSlot, toSlotExclusive, Items.COBBLESTONE) > 0) {
            return Optional.of(Blocks.COBBLESTONE);
        }
        Map<Block, Integer> totals = new HashMap<>();
        for (int slot = fromSlot; slot < toSlotExclusive; slot++) {
            ItemStack stack = container.getItem(slot);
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

    public static Optional<Block> selectMaterial(CompanionEntity companion) {
        return selectMaterial(companion.getInventory(), CompanionEntity.HOTBAR_SIZE, companion.getInventory().getContainerSize());
    }

    private static int countOf(Container container, int fromSlot, int toSlotExclusive, Item item) {
        int total = 0;
        for (int slot = fromSlot; slot < toSlotExclusive; slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * {@code FallingBlock} is excluded for a structural reason, not a cosmetic one: the staircase
     * builds strictly top-to-bottom, one full level at a time (see
     * {@link BranchGeometry#findNextIncompleteStaircaseCell}), so the row directly beneath any
     * placed block stays solid, untouched rock until its own turn - except a sand or gravel block
     * would lose that support the moment the row below it is dug out, falling into the hole before
     * it is filled and corrupting the structure. Every other candidate is safe by the same fact.
     */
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
