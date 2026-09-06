package com.dorosz.dropzone.ai.fishing;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.StorageNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionOpportunisticFishingGoal extends Goal {
    public static final int[] IDLE_RADIUS_STEPS = {4, 8, 12, 16};

    private static final int AUTO_FIELD_INDEX = 0;
    private static final int SHORE_SEARCH_RADIUS = 4;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double CAST_RANGE = 5.0D;
    private static final double CAST_RANGE_SQR = CAST_RANGE * CAST_RANGE;
    private static final double STAND_ARRIVAL_DISTANCE_SQR = 4.0D;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    public static final int COMMIT_DELAY_TICKS = 300;
    private static final int RESCAN_INTERVAL_TICKS = 40;
    private static final double STANDING_STILL_VELOCITY_SQR_THRESHOLD = 0.0025D;

    private final CompanionEntity companion;
    private final TickThrottle rescanThrottle = new TickThrottle();

    @Nullable
    private BlockPos targetSpot;
    @Nullable
    private BlockPos standPos;
    private int approachTicks;
    private long eligibleSinceTick = -1L;

    public CompanionOpportunisticFishingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!this.isEligible() || !this.isStandingStill()) {
            this.eligibleSinceTick = -1L;
            return false;
        }
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        long now = level.getGameTime();
        if (this.eligibleSinceTick < 0L) {
            this.eligibleSinceTick = now;
        }
        if (now - this.eligibleSinceTick < COMMIT_DELAY_TICKS) {
            return false;
        }
        if (!this.rescanThrottle.ready(now, RESCAN_INTERVAL_TICKS)) {
            return false;
        }
        return this.findAndCacheTarget(level);
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.isEligible()) {
            return false;
        }
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        if (this.targetSpot == null || this.standPos == null) {
            return false;
        }
        if (FishingSpotFinder.isValidSpotCenter(level, this.targetSpot) && FishingSpotFinder.isShorePosition(level, this.standPos)) {
            return true;
        }
        this.clearTarget();
        return this.findAndCacheTarget(level);
    }

    @Override
    public void start() {
        this.approachTicks = 0;
        CompanionAnglerRig.isRodEquipped(this.companion);
    }

    @Override
    public void tick() {
        if (!(this.companion.level() instanceof ServerLevel level) || this.targetSpot == null || this.standPos == null) {
            return;
        }
        BlockPos spot = this.targetSpot;
        BlockPos standPos = this.standPos;

        double spotDistanceSqr = this.companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(spot));
        double standDistanceSqr = this.companion.position().distanceToSqr(Vec3.atCenterOf(standPos));
        if (spotDistanceSqr > CAST_RANGE_SQR || standDistanceSqr > STAND_ARRIVAL_DISTANCE_SQR) {
            this.approachTicks++;
            if (this.companion.getNavigation().isDone()) {
                Path path = this.companion.getNavigation().createPath(standPos, 0);
                if (CompanionEntity.isPathUsable(path, standPos, STAND_ARRIVAL_DISTANCE_SQR)) {
                    this.companion.getNavigation().moveTo(path, SPEED_MODIFIER);
                } else {
                    this.companion.getNavigation().moveTo(standPos.getX() + 0.5D, standPos.getY(), standPos.getZ() + 0.5D, SPEED_MODIFIER);
                }
            }
            this.companion.getLookControl().setLookAt(Vec3.atCenterOf(spot));
            if (this.approachTicks >= APPROACH_TIMEOUT_TICKS) {
                this.clearTarget();
            }
            return;
        }

        this.companion.getLookControl().setLookAt(Vec3.atCenterOf(spot));
        CompanionAnglerRig.tick(this.companion, spot, this::deliverCatch);
    }

    @Override
    public void stop() {
        CompanionAnglerRig.stop(this.companion);
        this.clearTarget();
        this.eligibleSinceTick = -1L;
    }

    private boolean isEligible() {
        if (!this.companion.isJobEnabled(WorkJob.FISHING)) {
            return false;
        }
        if (this.companion.getWorkJobSettings(WorkJob.FISHING).fieldIndex() != AUTO_FIELD_INDEX) {
            return false;
        }
        CompanionMode mode = this.companion.getMode();
        if (mode != CompanionMode.FOLLOW && mode != CompanionMode.WANDER) {
            return false;
        }
        return this.companion.hasToolType(FishingRodItem.class);
    }

    private boolean isStandingStill() {
        return this.companion.getDeltaMovement().horizontalDistanceSqr() < STANDING_STILL_VELOCITY_SQR_THRESHOLD;
    }

    private boolean findAndCacheTarget(ServerLevel level) {
        int radius = idleRadiusBlocks(this.companion);
        BlockPos spot = FishingSpotFinder.findSpot(level, this.companion.blockPosition(), radius);
        if (spot == null) {
            return false;
        }
        BlockPos standPos = FishingSpotFinder.findShorePosition(level, spot, SHORE_SEARCH_RADIUS);
        if (standPos == null) {
            return false;
        }
        this.targetSpot = spot;
        this.standPos = standPos;
        this.approachTicks = 0;
        return true;
    }

    private void clearTarget() {
        this.targetSpot = null;
        this.standPos = null;
        this.approachTicks = 0;
    }

    private void deliverCatch(List<ItemStack> drops) {
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(this.companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(this.companion.level(), this.companion.blockPosition(), remainder);
            }
        }
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<Container> chest = StorageNetwork.depositTarget(this.companion, level, stack -> false)
                .flatMap(pos -> AssignedStorage.resolveContainerAt(level, pos));
        chest.ifPresent(target -> AssignedStorage.depositCargo(this.companion, target));
    }

    public static int idleRadiusBlocks(CompanionEntity companion) {
        int[] sliders = companion.getWorkJobSettings(WorkJob.FISHING).sliderIndices();
        int index = sliders.length > 0
                ? Math.max(0, Math.min(sliders[0], IDLE_RADIUS_STEPS.length - 1))
                : IDLE_RADIUS_STEPS.length / 2;
        return IDLE_RADIUS_STEPS[index];
    }
}
