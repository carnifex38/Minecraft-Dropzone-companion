package com.dorosz.dropzone.ai;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringRules;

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

    private final CompanionEntity companion;
    private int ticksUntilRepath;
    private int ticksUntilRefocus;
    private Vec3 focus;
    private int ticksUntilTheNextHop;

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
        if (distanceSquared > WALKS_STRAIGHT_FROM * WALKS_STRAIGHT_FROM) {
            if (this.ticksUntilRepath-- <= 0) {
                this.ticksUntilRepath = REPATH_INTERVAL_TICKS;
                this.companion.getNavigation().moveTo(spot.x, spot.y, spot.z, WALK_SPEED);
            }
            return;
        }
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

    @Override
    public void stop() {
        this.companion.getNavigation().stop();
    }
}
