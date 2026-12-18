package com.dorosz.dropzone.ai.mining;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.combat.CompanionHealthEatingGoal;
import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.profiling.AiProfiler;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionOpportunisticMiningGoal extends Goal {
    public static final int[] RANGE_STEPS = {4, 6, 8, 12};
    public static final int RANGE_SLIDER_INDEX = 1;
    public static final int WHILE_FOLLOWING_TOGGLE_INDEX = 1;
    public static final int LEASH_MARGIN_BLOCKS = 6;

    private static final double SPEED_MODIFIER = 1.0D;
    private static final int RESCAN_INTERVAL_TICKS = 20;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int APPROACH_TIMEOUT_TICKS = 160;
    private static final int ORDERED_APPROACH_TICKS_PER_BLOCK = 10;
    private static final int SWING_WINDUP_TICKS = 10;
    private static final double ARRIVED_RANGE_SQR = 1.44D;
    private static final String SCAN_BUCKET = AiProfiler.SCAN_PREFIX + "miningFollowScan";

    private final CompanionEntity companion;
    private final TickThrottle rescanThrottle = new TickThrottle();
    private final TickThrottle repathThrottle = new TickThrottle();

    @Nullable
    private BlockPos target;
    @Nullable
    private BlockPos standAt;
    private long approachStartedTick;
    private int approachTimeoutTicks = APPROACH_TIMEOUT_TICKS;
    private long windupStartedTick = -1L;
    private boolean targetIsOrdered;

    public CompanionOpportunisticMiningGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    public static int rangeBlocks(CompanionEntity companion) {
        return rangeBlocks(companion.getWorkJobSettings(WorkJob.MINING));
    }

    public static double leashBlocks(CompanionEntity companion) {
        double reach = rangeBlocks(companion) + LEASH_MARGIN_BLOCKS;
        return Math.min(reach, companion.getTetherDistance().blocks());
    }

    private static int rangeBlocks(WorkJobSettings settings) {
        int[] sliders = settings.sliderIndices();
        int index = RANGE_SLIDER_INDEX < sliders.length
                ? Mth.clamp(sliders[RANGE_SLIDER_INDEX], 0, RANGE_STEPS.length - 1)
                : RANGE_STEPS.length / 2;
        return RANGE_STEPS[index];
    }

    @Override
    public boolean canUse() {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        LivingEntity owner = this.companion.getOwner();
        if (!this.isEligible(level, owner)) {
            return false;
        }
        boolean ordered = this.companion.mineOrder().isActive(level.getGameTime());
        if (!ordered && !this.opportunisticMiningAllowed(owner, rangeBlocks(this.companion))) {
            return false;
        }
        if (!this.rescanThrottle.ready(level.getGameTime(), RESCAN_INTERVAL_TICKS)) {
            return false;
        }
        return this.findAndCacheTarget(level, owner, rangeBlocks(this.companion));
    }

    @Override
    public boolean canContinueToUse() {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        LivingEntity owner = this.companion.getOwner();
        if (!this.isEligible(level, owner) || this.target == null || !this.isWithinTargetKindReach(owner)) {
            return false;
        }
        if (this.isStillWorthMining(level, owner, this.target)) {
            return true;
        }
        this.clearTarget();
        return this.findAndCacheTarget(level, owner, leashBlocks(this.companion));
    }

    @Override
    public void tick() {
        if (!(this.companion.level() instanceof ServerLevel level) || this.target == null) {
            return;
        }
        this.companion.getLookControl().setLookAt(Vec3.atCenterOf(this.target));
        long now = level.getGameTime();
        if (AdventureOreFinder.canMineFromHere(this.companion, level, this.target)) {
            this.mineWhenWindupIsOver(level, now);
        } else {
            this.approach(level, now);
        }
    }

    @Override
    public void stop() {
        this.companion.getNavigation().stop();
        this.clearTarget();
    }

    private boolean isEligible(ServerLevel level, @Nullable LivingEntity owner) {
        if (owner == null || !owner.isAlive() || owner.level() != level || this.companion.getMode() != CompanionMode.FOLLOW) {
            return false;
        }
        if (this.companion.isPassenger()) {
            return false;
        }
        if (this.companion.getTarget() != null || this.companion.isDismissalRequested() || CompanionHealthEatingGoal.wantsToStartHealing(this.companion)) {
            return false;
        }
        return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && this.companion.hasToolType(PickaxeItem.class);
    }

    private boolean isWithinTargetKindReach(LivingEntity owner) {
        return this.targetIsOrdered || this.opportunisticMiningAllowed(owner, leashBlocks(this.companion));
    }

    private boolean opportunisticMiningAllowed(LivingEntity owner, double reachBlocks) {
        WorkJobSettings settings = this.companion.getWorkJobSettings(WorkJob.MINING);
        return settings.isTaskToggleOn(WorkJob.MINING, WHILE_FOLLOWING_TOGGLE_INDEX) && this.isWithinReach(owner, reachBlocks);
    }

    private boolean isWithinReach(LivingEntity owner, double reachBlocks) {
        return this.companion.distanceToSqr(owner) <= reachBlocks * reachBlocks;
    }

    private boolean isStillWorthMining(ServerLevel level, LivingEntity owner, BlockPos pos) {
        if (this.companion.getMiningState().failedTargets().isRecentlyFailed(pos)) {
            return false;
        }
        if (this.targetIsOrdered) {
            return this.companion.mineOrder().remaining().contains(pos)
                    && AdventureOreFinder.isWorthMining(this.companion, level, owner, pos, true);
        }
        double leash = leashBlocks(this.companion);
        return owner.blockPosition().distSqr(pos) <= leash * leash
                && AdventureOreFinder.isWorthMining(this.companion, level, owner, pos, false);
    }

    private Optional<AdventureOreFinder.Errand> findErrand(ServerLevel level, LivingEntity owner, double opportunisticReachBlocks) {
        this.targetIsOrdered = false;
        if (this.companion.mineOrder().isActive(level.getGameTime())) {
            Optional<AdventureOreFinder.Errand> ordered = AdventureOreFinder.findOrdered(this.companion, level, owner);
            this.targetIsOrdered = ordered.isPresent();
            if (ordered.isPresent()) {
                return ordered;
            }
        }
        if (!this.opportunisticMiningAllowed(owner, opportunisticReachBlocks)) {
            return Optional.empty();
        }
        return AdventureOreFinder.find(this.companion, level, owner, rangeBlocks(this.companion));
    }

    private boolean findAndCacheTarget(ServerLevel level, LivingEntity owner, double opportunisticReachBlocks) {
        long started = AiProfiler.start();
        Optional<AdventureOreFinder.Errand> found = this.findErrand(level, owner, opportunisticReachBlocks);
        AiProfiler.record(SCAN_BUCKET, started);
        if (found.isEmpty()) {
            return false;
        }
        this.target = found.get().ore();
        this.standAt = found.get().standAt();
        this.approachStartedTick = level.getGameTime();
        this.approachTimeoutTicks = this.targetIsOrdered
                ? APPROACH_TIMEOUT_TICKS + (int) Math.ceil(Math.sqrt(this.companion.blockPosition().distSqr(this.target)) * ORDERED_APPROACH_TICKS_PER_BLOCK)
                : APPROACH_TIMEOUT_TICKS;
        this.windupStartedTick = -1L;
        BlockState oreState = level.getBlockState(this.target);
        this.companion.recordOreDiscovered(oreState);
        if (!this.targetIsOrdered) {
            this.companion.tryBark("event.ore_found", oreState.getBlock().getName().getString());
        }
        return true;
    }

    private void mineWhenWindupIsOver(ServerLevel level, long now) {
        if (this.windupStartedTick < 0L) {
            this.windupStartedTick = now;
            this.companion.getNavigation().stop();
            this.companion.trySwapToToolType(PickaxeItem.class);
        }
        this.companion.swing(InteractionHand.MAIN_HAND);
        if (now - this.windupStartedTick < SWING_WINDUP_TICKS) {
            return;
        }
        BlockPos mined = this.target;
        boolean ordered = this.targetIsOrdered;
        this.clearTarget();
        if (!CompanionMiningController.tryMineScoutBlock(this.companion, level, mined, ordered)) {
            this.companion.getMiningState().failedTargets().recordFailure(mined);
            return;
        }
        if (ordered) {
            this.companion.mineOrder().finish(mined);
        }
        LivingEntity owner = this.companion.getOwner();
        if (owner != null) {
            this.findAndCacheTarget(level, owner, leashBlocks(this.companion));
        }
    }

    private void approach(ServerLevel level, long now) {
        if (this.target == null) {
            return;
        }
        if (now - this.approachStartedTick >= this.approachTimeoutTicks) {
            this.failTarget();
            return;
        }
        if (!this.companion.getNavigation().isDone()) {
            return;
        }
        BlockPos spot = this.standAt != null ? this.standAt : this.planStandingSpot(level);
        if (spot == null || this.hasArrivedAt(spot)) {
            this.failTarget();
            return;
        }
        this.standAt = spot;
        if (!this.companion.canProbePathNow() || !this.repathThrottle.ready(now, REPATH_INTERVAL_TICKS)) {
            return;
        }
        Path path = MiningStandingSpots.pathTo(this.companion, spot, this.targetIsOrdered ? MiningStandingSpots.FAR : MiningStandingSpots.NEARBY);
        if (path == null) {
            this.failTarget();
            return;
        }
        this.companion.getNavigation().moveTo(path, SPEED_MODIFIER);
    }

    @Nullable
    private BlockPos planStandingSpot(ServerLevel level) {
        LivingEntity owner = this.companion.getOwner();
        if (owner == null || this.target == null) {
            return null;
        }
        if (this.targetIsOrdered) {
            return MiningStandingSpots.findReachableAnywhere(this.companion, level, this.target).orElse(null);
        }
        return AdventureOreFinder.findStandingSpot(this.companion, level, owner, this.target, leashBlocks(this.companion)).orElse(null);
    }

    private boolean hasArrivedAt(BlockPos spot) {
        return this.companion.position().distanceToSqr(Vec3.atBottomCenterOf(spot)) <= ARRIVED_RANGE_SQR;
    }

    private void failTarget() {
        if (this.target != null) {
            this.companion.getMiningState().failedTargets().recordFailure(this.target);
        }
        this.clearTarget();
    }

    private void clearTarget() {
        this.target = null;
        this.standAt = null;
        this.windupStartedTick = -1L;
    }
}
