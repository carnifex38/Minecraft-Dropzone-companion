package com.dorosz.dropzone.ai.mining;

import java.util.Optional;
import java.util.function.Consumer;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.worksite.StaircaseMaterials;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * Drives a companion's mid-task trip to its assigned home chest to withdraw staircase-building
 * material, once a Branch or Quarry build state reports it has none. Deliberately separate from
 * {@link com.dorosz.dropzone.ai.work.CompanionBreakController}'s own chest round-trip - that one
 * only ever runs during a break, gated on a Work Job going inactive, and can't be reused for a
 * resupply needed in the middle of active work - but mirrors its navigate/arrive/timeout shape.
 * Takes a plain {@code Consumer<Block>} rather than a concrete build-state type so both Branch's
 * and Quarry's own staircases can share this one controller.
 */
public final class StaircaseSupplyController {
    private StaircaseSupplyController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final double ARRIVAL_DISTANCE_SQR = 4.0D;
    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    private static final int WITHDRAW_STACK_CAP = 64;

    /**
     * How long a companion waits after a withdraw trip concludes (whether it found material or not)
     * before it will be sent on another one - without this, a companion with no usable material
     * anywhere would re-issue navigation to the same empty chest every single tick forever instead
     * of quietly holding its claim in place, the same way an unloaded-chunk stall already does.
     */
    public static final int WITHDRAW_RETRY_COOLDOWN_TICKS = 200;

    /**
     * Advances one tick of an in-progress withdraw trip. Returns true once the trip is over - either
     * material was found and collected, or the chest turned out to have nothing usable, or the
     * companion never reached it in time - at which point the caller should clear its own
     * withdrawing flag, stamp its own last-attempt tick, and let normal target-finding resume.
     * {@code onMaterialFound} is called with whatever block was actually withdrawn, once - the
     * caller's own build state adopts it as the material to build with from here on.
     */
    public static boolean tick(CompanionEntity companion, int ticksElapsed, Consumer<Block> onMaterialFound) {
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty()) {
            return true;
        }
        BlockPos pos = chestPos.get();
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(pos)) <= ARRIVAL_DISTANCE_SQR) {
            AssignedStorage.resolveChest(companion).ifPresent(chest -> withdrawFrom(companion, onMaterialFound, chest));
            return true;
        }
        if (companion.getNavigation().isDone()) {
            companion.getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, SPEED_MODIFIER);
        }
        return ticksElapsed >= WITHDRAW_TIMEOUT_TICKS;
    }

    private static void withdrawFrom(CompanionEntity companion, Consumer<Block> onMaterialFound, Container chest) {
        Optional<Block> material = StaircaseMaterials.selectMaterial(chest, 0, chest.getContainerSize());
        material.ifPresent(block -> {
            ItemStack extracted = AssignedStorage.extract(chest, block.asItem(), WITHDRAW_STACK_CAP);
            if (extracted.isEmpty()) {
                return;
            }
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
            if (!remainder.isEmpty()) {
                AssignedStorage.insert(chest, remainder);
            }
            // Adopt whatever was actually available, even if it differs from a stale prior
            // selection - the whole point of this trip is that the companion had none of that
            // material left, so there is nothing to stay consistent with anymore.
            onMaterialFound.accept(block);
        });
    }
}
