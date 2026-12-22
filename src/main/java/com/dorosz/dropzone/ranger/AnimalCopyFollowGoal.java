package com.dorosz.dropzone.ranger;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.entity.ClientTrackingRenewal;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

public final class AnimalCopyFollowGoal extends Goal {
    public static final double START_DISTANCE = 6.0D;
    public static final double STOP_DISTANCE = 3.0D;
    public static final double SLEEP_SPACING = 2.0D;
    private static final double SPEED = 1.1D;
    private static final int REPATH_INTERVAL_TICKS = 10;

    private final Mob copy;
    private final UUID companionId;
    private CompanionEntity companion;
    private int repathCooldown;

    AnimalCopyFollowGoal(Mob copy, UUID companionId) {
        this.copy = copy;
        this.companionId = companionId;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        CompanionEntity found = this.resolveCompanion();
        if (found == null || this.copy.isPassenger() || this.copy.isLeashed()) {
            return false;
        }
        this.companion = found;
        return found.isSleeping() || this.copy.distanceToSqr(found) > START_DISTANCE * START_DISTANCE;
    }

    @Override
    public boolean canContinueToUse() {
        CompanionEntity found = this.resolveCompanion();
        return found != null
                && !this.copy.isPassenger()
                && (found.isSleeping() || this.copy.distanceToSqr(found) > STOP_DISTANCE * STOP_DISTANCE);
    }

    @Override
    public void start() {
        this.repathCooldown = 0;
    }

    @Override
    public void stop() {
        this.companion = null;
        this.copy.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (this.companion == null) {
            return;
        }
        this.copy.getLookControl().setLookAt(this.companion, 10.0F, this.copy.getMaxHeadXRot());
        if (this.companion.isSleeping() && this.copy.distanceToSqr(this.companion) <= SLEEP_SPACING * SLEEP_SPACING) {
            this.copy.getNavigation().stop();
            return;
        }
        if (--this.repathCooldown > 0) {
            return;
        }
        this.repathCooldown = REPATH_INTERVAL_TICKS;
        double teleportDistance = this.companion.getTetherDistance().blocks();
        if (this.copy.distanceToSqr(this.companion) >= teleportDistance * teleportDistance && !this.isFighting()) {
            this.teleportBesideCompanion();
        } else {
            this.copy.getNavigation().moveTo(this.companion, SPEED);
        }
    }

    private boolean isFighting() {
        LivingEntity target = this.copy.getTarget();
        return target != null && target.isAlive();
    }

    private CompanionEntity resolveCompanion() {
        if (this.companion != null && this.companion.isAlive() && this.companion.level() == this.copy.level()) {
            return this.companion;
        }
        return AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
    }

    private void teleportBesideCompanion() {
        if (!(this.copy.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<Vec3> spot = AnimalCopyKeeper.findStandingSpotNear(level, this.copy, this.companion, 1.5D, 3.0D);
        spot.ifPresent(target -> {
            Vec3 from = this.copy.position();
            this.copy.moveTo(target.x, target.y, target.z, this.copy.getYRot(), this.copy.getXRot());
            this.copy.getNavigation().stop();
            ClientTrackingRenewal.renewAfterFarMove(this.copy, from);
        });
    }
}
