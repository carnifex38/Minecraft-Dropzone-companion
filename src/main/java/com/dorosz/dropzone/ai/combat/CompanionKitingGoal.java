package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

public class CompanionKitingGoal extends Goal {
    private static final int SWARM_ENTER_COUNT = 3;
    private static final int SWARM_EXIT_COUNT = 2;

    private static final double SWARM_SCAN_RADIUS = CompanionThreatSensor.MELEE_THREAT_RADIUS;

    private static final float STRAFE_BACKWARD = -0.5F;

    private static final float STRAFE_SIDE = 0.5F;

    private static final int LOOKAHEAD_STEPS = 3;

    private static final float[][] RETREAT_DIRECTIONS = {
            {STRAFE_BACKWARD, 0.0F},
            {STRAFE_BACKWARD, STRAFE_SIDE},
            {STRAFE_BACKWARD, -STRAFE_SIDE},
            {0.0F, STRAFE_SIDE},
            {0.0F, -STRAFE_SIDE},
    };
    private static final float LOOK_MAX_YAW = 30.0F;
    private static final float LOOK_MAX_PITCH = 30.0F;

    private static final long REACHABILITY_REFRESH_TICKS = 10L;

    private static final int MAX_REACHABILITY_CHECKS_PER_REFRESH = 8;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    private long lastReachabilityRefresh;
    private int cachedChaserCount;
    @Nullable
    private Monster cachedNearestChaser;

    public CompanionKitingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getTarget() == null || !this.canWieldMelee()) {
            return false;
        }
        int chaserCount = this.countChasers();
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] kiting canUse: reachableChaserCount={} primary={}",
                    chaserCount, this.companion.getTarget()
            );
        }
        return chaserCount >= SWARM_ENTER_COUNT;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getTarget() == null || !this.canWieldMelee()) {
            return false;
        }

        return this.countChasers() > SWARM_EXIT_COUNT;
    }

    @Override
    public void start() {
        this.companion.setAggressive(true);

        this.companion.getNavigation().stop();
    }

    @Override
    public void stop() {
        this.companion.setAggressive(false);
        this.companion.getNavigation().stop();
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone] kiting: exiting (chaserCount={})", this.countChasers());
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity primaryThreat = this.companion.getTarget();
        if (primaryThreat == null) {
            return;
        }
        this.companion.lookAt(primaryThreat, LOOK_MAX_YAW, LOOK_MAX_PITCH);

        Monster nearest = this.findNearestChaser();
        if (nearest != null
                && this.companion.isWithinMeleeAttackRange(nearest)
                && this.companion.getSensing().hasLineOfSight(nearest)
                && this.companion.isAttackReady()) {
            this.companion.swing(InteractionHand.MAIN_HAND);
            this.companion.doHurtTarget(nearest);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] kiting attack: target={} primary={}", nearest, primaryThreat);
            }
        }

        this.companion.getNavigation().stop();

        float bestForward = 0.0F;
        float bestStrafe = 0.0F;
        int bestOpenSteps = 0;
        for (float[] direction : RETREAT_DIRECTIONS) {
            int openSteps = this.openSpaceInDirection(direction[0], direction[1]);
            if (openSteps > bestOpenSteps) {
                bestOpenSteps = openSteps;
                bestForward = direction[0];
                bestStrafe = direction[1];
            }
        }
        if (bestOpenSteps > 0) {
            this.companion.getMoveControl().strafe(bestForward, bestStrafe);
        }

    }

    private Vec3 localToWorldOffset(float forward, float strafe) {
        float yawRad = this.companion.getYRot() * ((float) Math.PI / 180.0F);
        float sin = Mth.sin(yawRad);
        float cos = Mth.cos(yawRad);
        return new Vec3(forward * cos - strafe * sin, 0.0D, strafe * cos + forward * sin);
    }

    private int openSpaceInDirection(float forward, float strafe) {
        NodeEvaluator nodeEvaluator = this.companion.getNavigation().getNodeEvaluator();
        if (nodeEvaluator == null) {

            return LOOKAHEAD_STEPS;
        }
        Vec3 direction = this.localToWorldOffset(forward, strafe).normalize();
        int openSteps = 0;
        for (int step = 1; step <= LOOKAHEAD_STEPS; step++) {
            Vec3 offset = direction.scale(step);
            BlockPos target = BlockPos.containing(
                    this.companion.getX() + offset.x, this.companion.getBlockY(), this.companion.getZ() + offset.z
            );
            if (nodeEvaluator.getPathType(this.companion, target) != PathType.WALKABLE) {
                break;
            }
            openSteps++;
        }
        return openSteps;
    }

    @Nullable
    private Monster findNearestChaser() {
        this.refreshReachableChasers();
        return this.cachedNearestChaser;
    }

    private int countChasers() {
        this.refreshReachableChasers();
        return this.cachedChaserCount;
    }

    private void refreshReachableChasers() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastReachabilityRefresh < REACHABILITY_REFRESH_TICKS) {
            return;
        }

        if (!this.threatSensor.canCheckReachabilityNow()) {
            return;
        }
        this.lastReachabilityRefresh = time;

        List<CompanionThreatSensor.ThreatReading> chasing = new ArrayList<>();
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(SWARM_SCAN_RADIUS)) {
            if (reading.hostile().getTarget() == this.companion) {
                chasing.add(reading);
            }
        }
        chasing.sort(Comparator.comparingDouble(CompanionThreatSensor.ThreatReading::distanceSqr));

        int count = 0;
        Monster nearest = null;
        double nearestDistanceSqr = Double.MAX_VALUE;
        int checked = 0;
        for (CompanionThreatSensor.ThreatReading reading : chasing) {
            if (checked >= MAX_REACHABILITY_CHECKS_PER_REFRESH) {
                break;
            }
            checked++;
            if (!this.threatSensor.canReachByMelee(reading.hostile())) {
                continue;
            }
            count++;
            if (reading.distanceSqr() < nearestDistanceSqr) {
                nearestDistanceSqr = reading.distanceSqr();
                nearest = reading.hostile();
            }
        }
        this.cachedChaserCount = count;
        this.cachedNearestChaser = nearest;
    }

    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
