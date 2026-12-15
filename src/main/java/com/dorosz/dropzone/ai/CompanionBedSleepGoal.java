package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionThreatSensor;
import com.dorosz.dropzone.ai.pathfinding.PathSearchBudget;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSleep;
import com.dorosz.dropzone.entity.CompanionSleep.WakeCause;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class CompanionBedSleepGoal extends Goal {
    private enum Phase {
        WALKING_TO_BED,
        LYING_IN_BED
    }

    private static final double WALK_SPEED_MODIFIER = 1.0D;

    private static final double SLEEP_START_DISTANCE = 2.0D;
    private static final double SLEEP_START_DISTANCE_SQR = SLEEP_START_DISTANCE * SLEEP_START_DISTANCE;

    private static final int VERTICAL_SEARCH_MIN = -2;
    private static final int VERTICAL_SEARCH_MAX = 6;

    private static final int SCAN_INTERVAL_TICKS = 100;
    private static final int RESCAN_AFTER_FINDING_A_BED_TAKEN_TICKS = 20;
    private static final int THREAT_CHECK_INTERVAL = 10;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int MAX_REPATHS_WITHOUT_PROGRESS = 2;
    private static final double PROGRESS_SQR = 0.25D;
    private static final int WALK_TIMEOUT_TICKS = 400;
    private static final int FIRST_UNREACHABLE_BED_MEMORY_TICKS = 300;
    private static final int MAX_UNREACHABLE_BED_DOUBLINGS = 3;
    private static final int UNREACHABLE_BED_MEMORY_TICKS = 2400;

    private static final double SLEEPING_EYE_OFFSET_Y = 0.6875D + 0.2D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;
    private final Map<Long, Long> unreachableBedsUntilTick = new HashMap<>();
    private final Map<Long, Integer> unreachableBedFailures = new HashMap<>();

    private Phase phase = Phase.WALKING_TO_BED;
    @Nullable
    private BlockPos targetBed;
    private WakeCause wakeCauseIfStoppedNow = WakeCause.PREEMPTED;
    private long nextScanAtTick;
    private int threatCheckTimer;
    private long walkStartedAtTick;
    private long nextRepathAtTick;
    private double closestApproachSqr;
    private int repathsWithoutProgress;

    public CompanionBedSleepGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!CompanionSleep.wantsToBeInBed(this.companion)) {
            return false;
        }
        if (this.companion.isSleeping()) {
            BlockPos sleepingPos = this.companion.getSleepingPos().orElse(null);
            if (sleepingPos == null) {
                return false;
            }
            this.targetBed = sleepingPos;
            this.phase = Phase.LYING_IN_BED;
            return true;
        }
        long now = this.companion.level().getGameTime();
        CompanionSleep sleep = this.companion.sleep();
        if (now < this.nextScanAtTick || !sleep.mayGoToBed(now)) {
            return false;
        }
        this.nextScanAtTick = now + SCAN_INTERVAL_TICKS;
        BlockPos bed = this.findNearbyBed(now);
        if (bed == null || !sleep.mayGoToBed(now)) {
            return false;
        }
        this.targetBed = bed;
        this.phase = Phase.WALKING_TO_BED;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        this.wakeCauseIfStoppedNow = this.companion.isDismissalRequested() ? WakeCause.TRAVEL : WakeCause.PREEMPTED;
        if (!CompanionSleep.wantsToBeInBed(this.companion)) {
            this.wakeCauseIfStoppedNow = this.companion.sleep().causeOfNoLongerWantingBed();
            return false;
        }
        boolean lying = this.companion.isSleeping();
        if (this.phase == Phase.LYING_IN_BED && !lying) {
            return false;
        }
        if (lying) {
            this.phase = Phase.LYING_IN_BED;
        } else if (this.targetBed == null) {
            return false;
        }
        if (--this.threatCheckTimer <= 0) {
            this.threatCheckTimer = THREAT_CHECK_INTERVAL;
            BlockPos bed = lying ? this.companion.getSleepingPos().orElse(null) : this.targetBed;
            Monster watcher = bed != null ? this.monsterInViewOf(bed) : null;
            if (watcher != null) {
                this.giveUpBedBecauseOf(watcher);
                this.wakeCauseIfStoppedNow = WakeCause.MONSTER_IN_VIEW;
                return false;
            }
        }
        return true;
    }

    @Override
    public void start() {
        long now = this.companion.level().getGameTime();
        this.threatCheckTimer = THREAT_CHECK_INTERVAL;
        this.wakeCauseIfStoppedNow = WakeCause.PREEMPTED;
        this.walkStartedAtTick = now;
        this.nextRepathAtTick = now + REPATH_INTERVAL_TICKS;
        this.closestApproachSqr = Double.MAX_VALUE;
        this.repathsWithoutProgress = 0;
        if (this.phase == Phase.WALKING_TO_BED) {
            this.companion.sleep().claimBed(this.targetBed);
            this.walkToBed();
        }
    }

    @Override
    public void tick() {
        if (this.companion.isSleeping()) {
            this.phase = Phase.LYING_IN_BED;
            return;
        }
        if (this.phase == Phase.LYING_IN_BED || this.targetBed == null) {
            return;
        }
        long now = this.companion.level().getGameTime();
        double distanceSqr = this.companion.distanceToSqr(Vec3.atCenterOf(this.targetBed));
        if (distanceSqr <= SLEEP_START_DISTANCE_SQR) {
            this.lieDownOrLeaveTheBed();
        } else if (now - this.walkStartedAtTick > WALK_TIMEOUT_TICKS) {
            this.giveUpOnUnreachableBed();
        } else if (this.companion.getNavigation().isDone() && now >= this.nextRepathAtTick) {
            this.nextRepathAtTick = now + REPATH_INTERVAL_TICKS;
            this.repathTowardBed(distanceSqr);
        }
    }

    private void repathTowardBed(double distanceSqr) {
        if (distanceSqr < this.closestApproachSqr - PROGRESS_SQR) {
            this.closestApproachSqr = distanceSqr;
            this.repathsWithoutProgress = 0;
        } else {
            this.repathsWithoutProgress++;
        }
        if (this.repathsWithoutProgress >= MAX_REPATHS_WITHOUT_PROGRESS) {
            this.giveUpOnUnreachableBed();
            return;
        }
        this.walkToBed();
    }

    @Override
    public void stop() {
        this.companion.sleep().releaseClaimedBed();
        this.companion.wakeUp(this.wakeCauseIfStoppedNow);
        this.companion.getNavigation().stop();
        this.targetBed = null;
        this.phase = Phase.WALKING_TO_BED;
        this.wakeCauseIfStoppedNow = WakeCause.PREEMPTED;
    }

    private void lieDownOrLeaveTheBed() {
        BlockPos bed = this.targetBed;
        if (this.isFreeBed(this.companion.level(), bed) && this.monsterInViewOf(bed) == null) {
            this.companion.getNavigation().stop();
            this.companion.startSleeping(bed);
            this.unreachableBedFailures.clear();
            this.phase = Phase.LYING_IN_BED;
            this.companion.debugCombatLog("companion bedSleep: started sleeping at {}", bed);
        } else {
            this.nextScanAtTick = this.companion.level().getGameTime() + RESCAN_AFTER_FINDING_A_BED_TAKEN_TICKS;
            this.targetBed = null;
        }
    }

    private void walkToBed() {
        this.companion.moveToWithMinimumSearchNodes(
                this.targetBed.getX() + 0.5D, this.targetBed.getY() + 1D, this.targetBed.getZ() + 0.5D, WALK_SPEED_MODIFIER,
                PathSearchBudget.BED_WALK_NODES
        );
    }

    private void giveUpOnUnreachableBed() {
        long now = this.companion.level().getGameTime();
        int failures = this.unreachableBedFailures.merge(this.targetBed.asLong(), 1, Integer::sum);
        long memoryTicks = Math.min(UNREACHABLE_BED_MEMORY_TICKS, (long) FIRST_UNREACHABLE_BED_MEMORY_TICKS << Math.min(failures - 1, MAX_UNREACHABLE_BED_DOUBLINGS));
        this.unreachableBedsUntilTick.put(this.targetBed.asLong(), now + memoryTicks);
        Dropzone.LOGGER.info("[dropzone-sleep] companion {} at {} could not get to the bed at {} (walked {} ticks, {} tries without getting closer, failure number {} for that bed); she skips it for {} ticks",
                this.companion.getUUID(), this.companion.blockPosition(), this.targetBed, now - this.walkStartedAtTick, this.repathsWithoutProgress, failures, memoryTicks);
        this.companion.debugCombatLog("companion bedSleep: cannot get to the bed at {}, trying another one", this.targetBed);
        this.companion.getNavigation().stop();
        this.targetBed = null;
    }

    private void giveUpBedBecauseOf(Monster watcher) {
        this.companion.bedRest().cancel();
        int streak = this.companion.sleep().giveUp(this.companion.level().getGameTime());
        ResourceLocation watcherType = BuiltInRegistries.ENTITY_TYPE.getKey(watcher.getType());
        this.companion.debugCombatLog("companion bedSleep: {} can see the bed, giving it up (give-up number {} in a row)", watcherType, streak);
        if (streak == CompanionSleep.GIVE_UP_STREAK_WORTH_A_LOG_LINE) {
            Dropzone.LOGGER.info("[dropzone-sleep] companion {} at {} has had to give up her bed {} times in a row because a monster keeps coming into view of it (latest: {} at {}); she waits longer after each",
                    this.companion.getUUID(), this.companion.blockPosition(), streak, watcherType, watcher.blockPosition());
        }
    }

    @Nullable
    private Monster monsterInViewOf(BlockPos bed) {
        Level level = this.companion.level();
        Vec3 eyes = new Vec3(bed.getX() + 0.5D, bed.getY() + SLEEPING_EYE_OFFSET_Y, bed.getZ() + 0.5D);
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(this.companion.getHomeRadius())) {
            Monster hostile = reading.hostile();
            if (!this.keepsASleeperUp(hostile)) {
                continue;
            }
            ClipContext sight = new ClipContext(eyes, hostile.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.companion);
            if (level.clip(sight).getType() == HitResult.Type.MISS) {
                this.companion.sleep().noteMonsterInView(level.getGameTime());
                return hostile;
            }
        }
        return null;
    }

    private boolean keepsASleeperUp(Monster hostile) {
        if (!hostile.isAlive() || hostile.isAlliedTo(this.companion)) {
            return false;
        }
        return !(this.companion.getOwner() instanceof Player owner) || hostile.isPreventingPlayerRest(owner);
    }

    private boolean isFreeBed(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.isBed(level, pos, this.companion) || !state.hasProperty(BedBlock.FACING) || !state.hasProperty(BedBlock.OCCUPIED)) {
            return false;
        }
        return !state.getValue(BedBlock.OCCUPIED) || level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), LivingEntity::isSleeping).isEmpty();
    }

    private static BlockPos headPartOf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(BedBlock.PART) || !state.hasProperty(BedBlock.FACING)) {
            return pos;
        }
        return state.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(BedBlock.FACING));
    }

    private Set<Long> bedsClaimedByOtherCompanions(ServerLevel level, BlockPos home, int radius) {
        Set<Long> claimed = new HashSet<>();
        for (CompanionEntity other : level.getEntitiesOfClass(CompanionEntity.class, new AABB(home).inflate(radius),
                candidate -> candidate != this.companion && candidate.isAlive())) {
            BlockPos bed = other.sleep().claimedBed();
            if (bed != null) {
                claimed.add(bed.asLong());
            }
        }
        return claimed;
    }

    @Nullable
    private BlockPos findNearbyBed(long now) {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        if (homePos.isEmpty()) {
            return null;
        }
        BlockPos home = homePos.get();
        int radius = this.companion.getHomeRadius();
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return null;
        }
        this.unreachableBedsUntilTick.values().removeIf(until -> until <= now);
        Set<Long> claimedByOthers = this.bedsClaimedByOtherCompanions(level, home, radius);
        return level.getPoiManager().findClosest(
                holder -> holder.is(PoiTypes.HOME),
                pos -> pos.getY() - home.getY() >= VERTICAL_SEARCH_MIN
                        && pos.getY() - home.getY() <= VERTICAL_SEARCH_MAX
                        && this.isFreeBed(level, pos)
                        && !claimedByOthers.contains(headPartOf(level, pos).asLong())
                        && !this.unreachableBedsUntilTick.containsKey(headPartOf(level, pos).asLong())
                        && this.monsterInViewOf(headPartOf(level, pos)) == null,
                home,
                radius,
                PoiManager.Occupancy.ANY
        ).map(pos -> headPartOf(level, pos)).orElse(null);
    }
}
