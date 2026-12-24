package com.dorosz.dropzone.ai;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringRules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

public class CompanionWatchSparringGoal extends Goal {
    private static final double WALK_SPEED = 1.0D;
    private static final double CLOSE_ENOUGH_TO_THE_SPOT = 0.75D;
    private static final double WALKS_STRAIGHT_FROM = 3.0D;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int REFOCUS_INTERVAL_TICKS = 5;
    private static final float TURN_SPEED = 30.0F;
    private static final float FIRST_HOP_COMES_EARLY = 0.25F;
    private static final int GIVES_UP_GOING_ROUND_AFTER_TICKS = 20 * 30;

    private final CompanionEntity companion;
    private int ticksUntilRepath;
    private int ticksUntilRefocus;
    private Vec3 focus;
    private int ticksUntilTheNextHop;
    private int ticksSpentGoingRound;

    public CompanionWatchSparringGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.companion.sparring().isWatching()
                && this.companion.getTarget() == null
                && !this.companion.isSleeping()
                && !this.companion.isEmergencyRetreating();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void start() {
        this.ticksUntilRepath = 0;
        this.ticksUntilRefocus = 0;
        this.focus = null;
        this.ticksSpentGoingRound = 0;
        if (this.ticksUntilTheNextHop <= 0) {
            this.ticksUntilTheNextHop = this.waitForAFreshHop();
        }
    }

    private int waitForAFreshHop() {
        return SparringRules.waitUntilTheNextExcitedHop(this.companion.getRandom().nextFloat() * FIRST_HOP_COMES_EARLY, 1.0F);
    }

    private void hopNowAndThen(boolean standsAtItsSpot) {
        if (!standsAtItsSpot || !this.companion.sparring().isWatchingAFightInFullSwing()) {
            this.ticksUntilTheNextHop = Math.max(this.ticksUntilTheNextHop, SparringRules.SECOND_HOP_FOLLOWS_AFTER_TICKS);
            return;
        }
        if (this.ticksUntilTheNextHop-- > 0) {
            return;
        }
        this.ticksUntilTheNextHop = this.companion.sparring().hopWithExcitement()
                ? SparringRules.waitUntilTheNextExcitedHop(this.companion.getRandom().nextFloat(), this.companion.getRandom().nextFloat())
                : SparringRules.SECOND_HOP_FOLLOWS_AFTER_TICKS;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Vec3 spot = this.companion.sparring().watchSpot().orElse(null);
        if (spot == null) {
            return;
        }
        double distanceSquared = this.companion.position().distanceToSqr(spot);
        Vec3 nextStep = this.nextStepTowards(spot);
        boolean goesRound = nextStep != spot;
        if (goesRound) {
            this.ticksSpentGoingRound++;
        }
        if (goesRound || distanceSquared > WALKS_STRAIGHT_FROM * WALKS_STRAIGHT_FROM) {
            this.companion.setSprintToMatchOwner(true);
            if (this.ticksUntilRepath-- <= 0) {
                this.ticksUntilRepath = REPATH_INTERVAL_TICKS;
                this.companion.getNavigation().moveTo(nextStep.x, nextStep.y, nextStep.z, WALK_SPEED);
            }
            return;
        }
        this.companion.setSprintToMatchOwner(false);
        this.companion.getNavigation().stop();
        if (distanceSquared > CLOSE_ENOUGH_TO_THE_SPOT * CLOSE_ENOUGH_TO_THE_SPOT) {
            this.companion.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, WALK_SPEED);
        }
        if (this.ticksUntilRefocus-- <= 0) {
            this.ticksUntilRefocus = REFOCUS_INTERVAL_TICKS;
            this.focus = SparringBellBlockEntity.whatToWatch(this.companion).orElse(null);
        }
        this.hopNowAndThen(distanceSquared <= CLOSE_ENOUGH_TO_THE_SPOT * CLOSE_ENOUGH_TO_THE_SPOT);
        if (this.focus != null) {
            this.companion.getLookControl().setLookAt(this.focus.x, this.focus.y, this.focus.z, TURN_SPEED, TURN_SPEED);
        }
    }

    private Vec3 nextStepTowards(Vec3 spot) {
        if (this.ticksSpentGoingRound > GIVES_UP_GOING_ROUND_AFTER_TICKS) {
            return spot;
        }
        BlockPos bellPos = this.companion.sparring().watchedBell().orElse(null);
        if (bellPos == null || !this.companion.level().isLoaded(bellPos)
                || !(this.companion.level().getBlockEntity(bellPos) instanceof SparringBellBlockEntity bell)) {
            return spot;
        }
        Vec3 centre = Vec3.atBottomCenterOf(bell.arenaCentre());
        Vec3 here = this.companion.position();
        SparringArena.Spot step = bell.arena().nextStepRoundTheOutside(here.x - centre.x, here.z - centre.z, spot.x - centre.x, spot.z - centre.z);
        if (step.east() == spot.x - centre.x && step.south() == spot.z - centre.z) {
            return spot;
        }
        return new Vec3(centre.x + step.east(), spot.y, centre.z + step.south());
    }

    @Override
    public void stop() {
        this.companion.setSprintToMatchOwner(false);
        this.companion.getNavigation().stop();
    }
}
