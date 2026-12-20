package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.phys.Vec3;

public class CompanionRangedAttackGoal extends RangedBowAttackGoal<CompanionEntity> {

    public static final float ATTACK_RADIUS = 50.0F;

    public static final double STANDOFF_DISTANCE = 8.0D;

    public static final int DEFAULT_ATTACK_INTERVAL_TICKS = 20;

    private static final long HEADING_REFRESH_TICKS = 3L;

    private final CompanionEntity companion;

    @Nullable
    private Vec3 retreatHeading;
    private long nextHeadingTick;

    public CompanionRangedAttackGoal(CompanionEntity companion) {
        super(companion, 1.0D, DEFAULT_ATTACK_INTERVAL_TICKS, ATTACK_RADIUS);
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.companion.getProfile().allowsBow() && !this.companion.fightsAsCaster() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getProfile().allowsBow() && !this.companion.fightsAsCaster() && super.canContinueToUse();
    }

    @Override
    public void start() {
        super.start();
        this.setMinAttackInterval(this.companion.growthRuntime().active().bowIntervalOr(DEFAULT_ATTACK_INTERVAL_TICKS));
    }

    @Override
    public void stop() {
        super.stop();
        this.retreatHeading = null;
    }

    @Override
    public void tick() {
        super.tick();
        this.keepStandoff();
    }

    private void keepStandoff() {
        LivingEntity target = this.companion.getTarget();
        if (target == null
                || !this.companion.getProfile().fightsFromRange()
                || this.companion.getMode() == CompanionMode.STAY
                || this.companion.distanceTo(target) >= STANDOFF_DISTANCE) {
            this.retreatHeading = null;
            return;
        }
        long now = this.companion.level().getGameTime();
        if (now >= this.nextHeadingTick) {
            this.nextHeadingTick = now + HEADING_REFRESH_TICKS;
            this.retreatHeading = CompanionSteering.firstOpenHeading(this.companion, CompanionSteering.bearingAwayFrom(this.companion, target));
        }
        if (this.retreatHeading != null) {
            CompanionSteering.backOff(this.companion, this.retreatHeading, 1.0F);
        }
    }
}
