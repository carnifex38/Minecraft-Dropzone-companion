package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionThreatSensor {

    public static final double MELEE_THREAT_RADIUS = 24.0D;

    private static final double RANGED_THREAT_RADIUS = 32.0D;

    private static final int ESCAPE_CANDIDATE_ATTEMPTS = 5;

    private static final double RANGED_ENGAGE_RADIUS_SQR =
            (double) CompanionRangedAttackGoal.ATTACK_RADIUS * CompanionRangedAttackGoal.ATTACK_RADIUS;

    private final CompanionEntity companion;

    public CompanionThreatSensor(CompanionEntity companion) {
        this.companion = companion;
    }

    public record ThreatReading(Monster hostile, double distanceSqr, boolean isRangedThreat, boolean hasLineOfSight) {
    }

    public List<ThreatReading> scanThreats(double radius) {
        List<Monster> nearby = this.companion.level().getEntitiesOfClass(Monster.class, this.companion.getBoundingBox().inflate(radius));
        List<ThreatReading> readings = new ArrayList<>(nearby.size());
        for (Monster hostile : nearby) {
            readings.add(new ThreatReading(
                    hostile,
                    this.companion.distanceToSqr(hostile),
                    hostile instanceof RangedAttackMob,
                    this.companion.getSensing().hasLineOfSight(hostile)
            ));
        }
        return readings;
    }

    public boolean canReachByMelee(LivingEntity target) {
        double meleeReachSqr = Mth.square(this.companion.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        if (this.companion.distanceToSqr(target) <= meleeReachSqr) {
            return true;
        }

        if (!this.companion.getSensing().hasLineOfSight(target)) {
            return false;
        }
        Path path = this.companion.getNavigation().createPath(target, 0);
        return path != null && path.canReach();
    }

    public boolean canCheckReachabilityNow() {
        return this.companion.onGround() || this.companion.isInLiquid() || this.companion.isPassenger();
    }

    public boolean isEffectivelyEngageable(LivingEntity target) {
        if (this.canReachByMelee(target)) {
            return true;
        }
        return CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND))
                && this.companion.getSensing().hasLineOfSight(target)
                && this.companion.distanceToSqr(target) <= RANGED_ENGAGE_RADIUS_SQR;
    }

    @Nullable
    public Vec3 findWeightedThreatCentroid() {
        List<ThreatReading> relevant = this.relevantThreats();
        return averagePosition(relevant);
    }

    @Nullable
    public Vec3 findEscapeDestination(int searchRadius, int searchVertical) {
        List<ThreatReading> relevant = this.relevantThreats();
        Vec3 centroid = averagePosition(relevant);
        if (centroid == null) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] threatSensor findEscapeDestination: no relevant threats, nothing to flee from");
            }
            return null;
        }

        Vec3 best = null;
        double bestMinDistanceSqr = -1.0D;
        int nonNullAttempts = 0;
        for (int attempt = 0; attempt < ESCAPE_CANDIDATE_ATTEMPTS; attempt++) {
            Vec3 candidate = DefaultRandomPos.getPosAway(this.companion, searchRadius, searchVertical, centroid);
            if (candidate == null) {
                continue;
            }
            nonNullAttempts++;
            double minDistanceSqr = nearestThreatDistanceSqr(candidate, relevant);
            if (minDistanceSqr > bestMinDistanceSqr) {
                bestMinDistanceSqr = minDistanceSqr;
                best = candidate;
            }
        }

        if (DebugSettings.isCombatDebugEnabled()) {
            long rangedCount = relevant.stream().filter(ThreatReading::isRangedThreat).count();
            Dropzone.LOGGER.info(
                    "[dropzone] threatSensor findEscapeDestination: relevantThreats={} (ranged={} melee={}) centroid={} attempts={} nonNull={} best={} bestMinDistance={}",
                    relevant.size(), rangedCount, relevant.size() - rangedCount, centroid,
                    ESCAPE_CANDIDATE_ATTEMPTS, nonNullAttempts, best,
                    best != null ? Math.sqrt(bestMinDistanceSqr) : -1.0
            );
        }
        return best;
    }

    private List<ThreatReading> relevantThreats() {
        double scanRadius = Math.max(MELEE_THREAT_RADIUS, RANGED_THREAT_RADIUS);
        List<ThreatReading> all = this.scanThreats(scanRadius);
        List<ThreatReading> relevant = new ArrayList<>(all.size());
        for (ThreatReading reading : all) {
            double tierRadius = reading.isRangedThreat() ? RANGED_THREAT_RADIUS : MELEE_THREAT_RADIUS;
            if (reading.distanceSqr() <= tierRadius * tierRadius) {
                relevant.add(reading);
            }
        }
        return relevant;
    }

    @Nullable
    private static Vec3 averagePosition(List<ThreatReading> readings) {
        if (readings.isEmpty()) {
            return null;
        }
        double sumX = 0.0D;
        double sumY = 0.0D;
        double sumZ = 0.0D;
        for (ThreatReading reading : readings) {
            Vec3 pos = reading.hostile().position();
            sumX += pos.x;
            sumY += pos.y;
            sumZ += pos.z;
        }
        int count = readings.size();
        return new Vec3(sumX / count, sumY / count, sumZ / count);
    }

    private static double nearestThreatDistanceSqr(Vec3 candidate, List<ThreatReading> readings) {
        double nearestSqr = Double.MAX_VALUE;
        for (ThreatReading reading : readings) {
            double distanceSqr = candidate.distanceToSqr(reading.hostile().position());
            if (distanceSqr < nearestSqr) {
                nearestSqr = distanceSqr;
            }
        }
        return nearestSqr;
    }
}
