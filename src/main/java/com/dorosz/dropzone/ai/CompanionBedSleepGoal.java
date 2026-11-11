package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionThreatSensor;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class CompanionBedSleepGoal extends Goal {
    private static final long NIGHT_START_TICK = 13000L;
    private static final long DAY_LENGTH_TICKS = 24000L;
    private static final double WALK_SPEED_MODIFIER = 1.0D;

    private static final double SLEEP_START_DISTANCE = 2.0D;
    private static final double SLEEP_START_DISTANCE_SQR = SLEEP_START_DISTANCE * SLEEP_START_DISTANCE;

    private static final int VERTICAL_SEARCH_MIN = -2;
    private static final int VERTICAL_SEARCH_MAX = 6;

    private static final int SCAN_INTERVAL_TICKS = 100;

    private static final int THREAT_CHECK_INTERVAL = 10;

    private static final int WAKE_COOLDOWN_TICKS = 100;

    public static final int CALM_BEFORE_BED_TICKS = 200;
    public static final int FIRST_GIVE_UP_COOLDOWN_TICKS = 100;
    public static final int LONGEST_GIVE_UP_COOLDOWN_TICKS = 1600;
    public static final int GIVE_UP_STREAK_FORGOTTEN_AFTER_TICKS = 2400;
    private static final int GIVE_UP_STREAK_WORTH_A_LOG_LINE = 3;

    private static final double SLEEPING_EYE_OFFSET_Y = 0.6875D + 0.2D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    @Nullable
    private BlockPos targetBed;
    private long nextScanAtTick;
    private int threatCheckTimer;
    private long wakeCooldownUntilTick;
    private long calmAgainAtTick;
    private long lastGiveUpTick;
    private int giveUpStreak;

    public CompanionBedSleepGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public static boolean isBedtimeFor(CompanionEntity companion) {
        return companion.getMode() == CompanionMode.HOME && isNight(companion.level());
    }

    public static long giveUpCooldownTicks(int streak) {
        int doublings = Math.max(0, Math.min(streak - 1, 30));
        return Math.min((long) FIRST_GIVE_UP_COOLDOWN_TICKS << doublings, LONGEST_GIVE_UP_COOLDOWN_TICKS);
    }

    @Override
    public boolean canUse() {
        if (!isBedtimeFor(this.companion)) {
            return false;
        }
        if (this.companion.isSleeping()) {

            BlockPos sleepingPos = this.companion.getSleepingPos().orElse(null);
            if (sleepingPos == null) {
                return false;
            }

            BlockPos correctedPos = headPartOf(this.companion.level(), sleepingPos);
            if (!correctedPos.equals(sleepingPos)) {
                this.companion.startSleeping(correctedPos);
                this.companion.debugCombatLog("companion bedSleep: corrected stale foot-anchored sleepingPos {} -> {}", sleepingPos, correctedPos);
            }
            this.targetBed = correctedPos;
            return true;
        }
        long gameTime = this.companion.level().getGameTime();
        if (gameTime < this.wakeCooldownUntilTick || gameTime < this.nextScanAtTick) {
            return false;
        }
        this.nextScanAtTick = gameTime + SCAN_INTERVAL_TICKS;
        this.targetBed = findNearbyBed();
        if (gameTime < this.calmAgainAtTick) {
            this.targetBed = null;
        }
        return this.targetBed != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!isBedtimeFor(this.companion)) {
            return false;
        }
        if (--this.threatCheckTimer <= 0) {
            this.threatCheckTimer = THREAT_CHECK_INTERVAL;
            BlockPos bed = this.companion.isSleeping() ? this.companion.getSleepingPos().orElse(null) : this.targetBed;
            Monster watcher = bed != null ? this.monsterInViewOf(bed) : null;
            if (watcher != null) {
                this.giveUpBedBecauseOf(watcher);
                return false;
            }
        }
        return this.companion.isSleeping() || this.targetBed != null;
    }

    @Override
    public void start() {
        this.threatCheckTimer = THREAT_CHECK_INTERVAL;
        if (this.companion.isSleeping() || this.targetBed == null) {

            return;
        }
        this.companion.getNavigation().moveTo(
                this.targetBed.getX() + 0.5D, this.targetBed.getY() + 1D, this.targetBed.getZ() + 0.5D, WALK_SPEED_MODIFIER
        );
    }

    @Override
    public void tick() {
        if (this.companion.isSleeping() || this.targetBed == null) {

            return;
        }
        if (this.companion.distanceToSqr(Vec3.atCenterOf(this.targetBed)) <= SLEEP_START_DISTANCE_SQR) {

            if (isFreeBed(this.companion.level(), this.targetBed) && this.monsterInViewOf(this.targetBed) == null) {
                this.companion.startSleeping(this.targetBed);
                this.companion.getNavigation().stop();
                this.companion.debugCombatLog("companion bedSleep: started sleeping at {}", this.targetBed);
            } else {
                this.targetBed = null;
            }
            return;
        }
        if (this.companion.getNavigation().isDone()) {

            this.companion.getNavigation().moveTo(
                    this.targetBed.getX() + 0.5D, this.targetBed.getY() + 1D, this.targetBed.getZ() + 0.5D, WALK_SPEED_MODIFIER
            );
        }
    }

    @Override
    public void stop() {
        if (this.companion.isSleeping()) {
            this.companion.stopSleeping();
            this.wakeCooldownUntilTick = Math.max(this.wakeCooldownUntilTick, this.companion.level().getGameTime() + WAKE_COOLDOWN_TICKS);
            this.companion.debugCombatLog("companion bedSleep: stopped sleeping (still night={})", isNight(this.companion.level()));
        }
        this.companion.getNavigation().stop();
        this.targetBed = null;
    }

    private static boolean isNight(Level level) {
        return level.getDayTime() % DAY_LENGTH_TICKS >= NIGHT_START_TICK;
    }

    private void giveUpBedBecauseOf(Monster watcher) {
        long now = this.companion.level().getGameTime();
        boolean followsAnother = now - this.lastGiveUpTick <= GIVE_UP_STREAK_FORGOTTEN_AFTER_TICKS && this.giveUpStreak > 0;
        this.giveUpStreak = followsAnother ? this.giveUpStreak + 1 : 1;
        this.lastGiveUpTick = now;
        long cooldown = giveUpCooldownTicks(this.giveUpStreak);
        this.wakeCooldownUntilTick = Math.max(this.wakeCooldownUntilTick, now + cooldown);
        ResourceLocation watcherType = BuiltInRegistries.ENTITY_TYPE.getKey(watcher.getType());
        this.companion.debugCombatLog("companion bedSleep: {} can see the bed, giving it up for {} ticks (give-up number {} in a row)",
                watcherType, cooldown, this.giveUpStreak);
        if (this.giveUpStreak == GIVE_UP_STREAK_WORTH_A_LOG_LINE) {
            Dropzone.LOGGER.info("[dropzone] companion {} at {} has had to give up her bed {} times in a row because a monster keeps coming into view of it (latest: {} at {}); she waits longer after each",
                    this.companion.getUUID(), this.companion.blockPosition(), this.giveUpStreak, watcherType, watcher.blockPosition());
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
                this.calmAgainAtTick = level.getGameTime() + CALM_BEFORE_BED_TICKS;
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
        return state.isBed(level, pos, this.companion)
                && state.hasProperty(BedBlock.FACING)
                && state.hasProperty(BedBlock.OCCUPIED)
                && !state.getValue(BedBlock.OCCUPIED);
    }

    private static BlockPos headPartOf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(BedBlock.PART) || !state.hasProperty(BedBlock.FACING)) {
            return pos;
        }
        return state.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(BedBlock.FACING));
    }

    @Nullable
    private BlockPos findNearbyBed() {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        if (homePos.isEmpty()) {
            return null;
        }
        BlockPos home = homePos.get();
        int radius = this.companion.getHomeRadius();
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return null;
        }
        return level.getPoiManager().findClosest(
                holder -> holder.is(PoiTypes.HOME),
                pos -> pos.getY() - home.getY() >= VERTICAL_SEARCH_MIN
                        && pos.getY() - home.getY() <= VERTICAL_SEARCH_MAX
                        && this.isFreeBed(level, pos)
                        && this.monsterInViewOf(headPartOf(level, pos)) == null,
                home,
                radius,
                PoiManager.Occupancy.ANY
        ).map(pos -> headPartOf(level, pos)).orElse(null);
    }
}
