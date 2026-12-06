package com.dorosz.dropzone.ai.mining;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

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
    public static final int SETTLE_TICKS = 40;
    public static final int LEASH_MARGIN_BLOCKS = 6;

    private static final double SPEED_MODIFIER = 1.0D;
    private static final int RESCAN_INTERVAL_TICKS = 40;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int APPROACH_TIMEOUT_TICKS = 160;
    private static final int SWING_WINDUP_TICKS = 10;
    private static final int FOLLOW_SUSPENSION_TICKS = 10;
    private static final double PARTIAL_PATH_END_RANGE_SQR = 6.25D;
    private static final double STANDING_STILL_VELOCITY_SQR_THRESHOLD = 0.0025D;
    private static final String SCAN_BUCKET = AiProfiler.SCAN_PREFIX + "miningFollowScan";

    private final CompanionEntity companion;
    private final TickThrottle rescanThrottle = new TickThrottle();
    private final TickThrottle repathThrottle = new TickThrottle();

    @Nullable
    private BlockPos target;
    private long eligibleSinceTick = -1L;
    private long approachStartedTick;
    private long windupStartedTick = -1L;

    public CompanionOpportunisticMiningGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    public static int rangeBlocks(CompanionEntity companion) {
        return rangeBlocks(companion.getWorkJobSettings(WorkJob.MINING));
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
        if (!this.isEligible(level, owner) || !this.isStandingStill()) {
            this.eligibleSinceTick = -1L;
            return false;
        }
        long now = level.getGameTime();
        if (this.eligibleSinceTick < 0L) {
            this.eligibleSinceTick = now;
        }
        if (now - this.eligibleSinceTick < SETTLE_TICKS || !this.rescanThrottle.ready(now, RESCAN_INTERVAL_TICKS)) {
            return false;
        }
        return this.findAndCacheTarget(level, owner);
    }

    @Override
    public boolean canContinueToUse() {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        LivingEntity owner = this.companion.getOwner();
        if (!this.isEligible(level, owner) || this.target == null) {
            return false;
        }
        if (this.isStillWorthMining(level, owner, this.target)) {
            return true;
        }
        this.clearTarget();
        return this.findAndCacheTarget(level, owner);
    }

    @Override
    public void start() {
        this.companion.suspendFollowFor(FOLLOW_SUSPENSION_TICKS);
    }

    @Override
    public void tick() {
        if (!(this.companion.level() instanceof ServerLevel level) || this.target == null) {
            return;
        }
        this.companion.suspendFollowFor(FOLLOW_SUSPENSION_TICKS);
        this.companion.getLookControl().setLookAt(Vec3.atCenterOf(this.target));
        long now = level.getGameTime();
        if (AdventureOreFinder.canMineFromHere(this.companion, level, this.target)) {
            this.mineWhenWindupIsOver(level, now);
        } else {
            this.approach(now);
        }
    }

    @Override
    public void stop() {
        this.companion.getNavigation().stop();
        this.companion.resumeFollow();
        this.clearTarget();
        this.eligibleSinceTick = -1L;
    }

    private boolean isEligible(ServerLevel level, @Nullable LivingEntity owner) {
        if (owner == null || !owner.isAlive() || owner.level() != level || this.companion.getMode() != CompanionMode.FOLLOW) {
            return false;
        }
        if (!this.companion.isJobEnabled(WorkJob.MINING) || this.companion.isPassenger()) {
            return false;
        }
        if (this.companion.getTarget() != null || this.companion.isDismissalRequested()) {
            return false;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !this.companion.hasToolType(PickaxeItem.class)) {
            return false;
        }
        WorkJobSettings settings = this.companion.getWorkJobSettings(WorkJob.MINING);
        if (!settings.isTaskToggleOn(WorkJob.MINING, WHILE_FOLLOWING_TOGGLE_INDEX)) {
            return false;
        }
        double leash = rangeBlocks(settings) + LEASH_MARGIN_BLOCKS;
        return this.companion.distanceToSqr(owner) <= leash * leash;
    }

    private boolean isStandingStill() {
        return this.companion.getDeltaMovement().horizontalDistanceSqr() < STANDING_STILL_VELOCITY_SQR_THRESHOLD;
    }

    private boolean isStillWorthMining(ServerLevel level, LivingEntity owner, BlockPos pos) {
        double leash = rangeBlocks(this.companion) + LEASH_MARGIN_BLOCKS;
        return owner.blockPosition().distSqr(pos) <= leash * leash
                && !this.companion.getMiningState().failedTargets().isRecentlyFailed(pos)
                && AdventureOreFinder.isWorthMining(this.companion, level, owner, pos);
    }

    private boolean findAndCacheTarget(ServerLevel level, LivingEntity owner) {
        long started = AiProfiler.start();
        Optional<BlockPos> found = AdventureOreFinder.find(this.companion, level, owner, rangeBlocks(this.companion));
        AiProfiler.record(SCAN_BUCKET, started);
        if (found.isEmpty()) {
            return false;
        }
        this.target = found.get();
        this.approachStartedTick = level.getGameTime();
        this.windupStartedTick = -1L;
        BlockState oreState = level.getBlockState(this.target);
        this.companion.recordOreDiscovered(oreState);
        this.companion.tryBark("event.ore_found", oreState.getBlock().getName().getString());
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
        this.clearTarget();
        if (!CompanionMiningController.tryMineScoutBlock(this.companion, level, mined)) {
            this.companion.getMiningState().failedTargets().recordFailure(mined);
            return;
        }
        LivingEntity owner = this.companion.getOwner();
        if (owner != null) {
            this.findAndCacheTarget(level, owner);
        }
    }

    private void approach(long now) {
        if (this.target == null) {
            return;
        }
        if (now - this.approachStartedTick >= APPROACH_TIMEOUT_TICKS) {
            this.failTarget();
            return;
        }
        if (!this.companion.getNavigation().isDone() || !this.repathThrottle.ready(now, REPATH_INTERVAL_TICKS)) {
            return;
        }
        Path path = this.companion.getNavigation().createPath(this.target, 1);
        if (!CompanionEntity.isPathUsable(path, this.target, PARTIAL_PATH_END_RANGE_SQR)) {
            this.failTarget();
            return;
        }
        this.companion.getNavigation().moveTo(path, SPEED_MODIFIER);
    }

    private void failTarget() {
        if (this.target != null) {
            this.companion.getMiningState().failedTargets().recordFailure(this.target);
        }
        this.clearTarget();
    }

    private void clearTarget() {
        this.target = null;
        this.windupStartedTick = -1L;
    }
}
