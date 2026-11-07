package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.ai.pathfinding.CompanionMoveControl;
import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionKitingDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.phys.Vec3;

public class CompanionKitingGoal extends Goal {
    public enum Pace {
        HOLD,
        WALK,
        RUN
    }

    private record Gap(double bisectorDegrees, double widthDegrees) {}

    private static final int SWARM_ENTER_COUNT = 3;
    private static final int WOUNDED_ENTER_COUNT = 1;
    private static final double WOUNDED_ENGAGE_RADIUS = 6.0D;

    private static final double SWARM_SCAN_RADIUS = CompanionThreatSensor.MELEE_THREAT_RADIUS;

    private static final float LOOK_MAX_YAW = 30.0F;
    private static final float LOOK_MAX_PITCH = 30.0F;

    private static final long REACHABILITY_REFRESH_TICKS = 10L;

    private static final int MAX_REACHABILITY_CHECKS_PER_REFRESH = 8;

    private static final int MAX_TRACKED_CHASERS = CompanionKitingDebugPayload.MAX_CHASERS;

    private static final long STEERING_REFRESH_TICKS = 3L;

    private static final int LOOKAHEAD_STEPS = 3;

    private static final double[] CANDIDATE_OFFSETS_DEGREES = {0.0D, 45.0D, -45.0D, 90.0D, -90.0D};

    private static final double CHASER_BLOCKING_RADIUS = 1.5D;

    private static final double GAP_SWITCH_MARGIN_DEGREES = 20.0D;

    private static final double SURROUNDED_GAP_DEGREES = 180.0D;

    private static final double STRIKE_REACH_MARGIN = 0.2D;

    private static final double STRIKE_WEAPON_REACH_MARGIN = 0.3D;

    private static final double MIN_STRIKE_RANGE = 1.0D;

    private static final double BACK_OFF_DISTANCE = 2.0D;

    private static final double BACK_OFF_RELEASE_DISTANCE = 2.6D;

    private static final int RUN_WHEN_CHASERS_CLOSE = 2;

    private static final float STRAFE_INPUT = 0.5F;

    private static final double STRAFE_SPEED_MODIFIER = 0.6D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;
    private final TickThrottle reachabilityThrottle;
    private final TickThrottle steeringThrottle;

    private int cachedChaserCount;
    private List<Monster> cachedChasers = List.of();
    private double nearestReachableChaserDistanceSqr = Double.MAX_VALUE;
    private boolean refreshedOnLastCheck;

    @Nullable
    private Vec3 heading;
    private Pace pace = Pace.HOLD;
    private float withdrawalIntensity;
    private double gapBisectorDegrees;
    private double gapWidthDegrees;

    public CompanionKitingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.reachabilityThrottle = new TickThrottle(companion.getId() % REACHABILITY_REFRESH_TICKS);
        this.steeringThrottle = new TickThrottle(companion.getId() % STEERING_REFRESH_TICKS);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public boolean refreshedOnLastCheck() {
        return this.refreshedOnLastCheck;
    }

    public Pace pace() {
        return this.pace;
    }

    public double headingBearingDegrees() {
        return this.heading == null ? Double.NaN : bearingDegrees(this.heading.x, this.heading.z);
    }

    public double strikeRange() {
        double weaponReach = CompanionCombat.integration().meleeReach(this.companion);
        if (weaponReach > 0.0D) {
            return Math.max(MIN_STRIKE_RANGE, weaponReach + STRIKE_WEAPON_REACH_MARGIN);
        }
        return Math.max(MIN_STRIKE_RANGE, this.companion.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) - STRIKE_REACH_MARGIN);
    }

    @Override
    public boolean canUse() {
        if (this.companion.getTarget() == null || !this.canWieldMelee()) {
            return false;
        }
        int chaserCount = this.countChasers();
        if (DebugSettings.isCombatDebugEnabled()) {
            this.companion.debugCombatLog("kiting canUse: reachableChaserCount={} primary={} wounded={}",
                    chaserCount, this.companion.getTarget(), this.companion.isBelowRetreatHealth());
        }
        return this.hasEnoughChasers();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getTarget() == null || !this.canWieldMelee()) {
            return false;
        }

        this.countChasers();
        return this.hasEnoughChasers();
    }

    @Override
    public void start() {
        this.companion.setAggressive(true);
        this.companion.getNavigation().stop();
        this.heading = null;
        this.pace = Pace.HOLD;
    }

    @Override
    public void stop() {
        this.companion.setAggressive(false);
        this.companion.setSprinting(false);
        this.companion.setXxa(0.0F);
        this.companion.getNavigation().stop();
        this.heading = null;
        this.pace = Pace.HOLD;
        this.withdrawalIntensity = 0.0F;
        this.companion.debugCombatLog("kiting: exiting (chaserCount={})", this.cachedChaserCount);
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

        this.refreshReachableChasers();
        if (this.companion.isAttackReady() && !this.companion.isHoldingGuard()) {
            Monster strikeTarget = this.nearestChaserWithin(this.strikeRange());
            if (strikeTarget != null) {
                this.companion.doHurtTarget(strikeTarget);
                this.companion.debugCombatLog("kiting attack: target={} primary={}", strikeTarget, primaryThreat);
            }
        }

        this.companion.getNavigation().stop();

        if (this.steeringThrottle.ready(this.companion.level().getGameTime(), STEERING_REFRESH_TICKS)) {
            this.refreshSteering();
        }
        this.applySteering();
    }

    private void refreshSteering() {
        List<Monster> chasers = this.liveChasers();
        double previousBearing = this.headingBearingDegrees();
        this.heading = null;
        this.withdrawalIntensity = 0.0F;
        if (chasers.isEmpty()) {
            this.pace = Pace.HOLD;
        } else {
            Gap gap = this.widestGap(chasers, previousBearing);
            this.gapBisectorDegrees = gap.bisectorDegrees();
            this.gapWidthDegrees = gap.widthDegrees();

            double nearestDistance = Double.MAX_VALUE;
            int chasersClose = 0;
            for (Monster chaser : chasers) {
                double distance = Math.sqrt(this.companion.distanceToSqr(chaser));
                nearestDistance = Math.min(nearestDistance, distance);
                if (distance <= BACK_OFF_DISTANCE) {
                    chasersClose++;
                }
            }
            boolean swarmed = gap.widthDegrees() < SURROUNDED_GAP_DEGREES || chasersClose >= RUN_WHEN_CHASERS_CLOSE;
            if (!swarmed && nearestDistance >= BACK_OFF_RELEASE_DISTANCE) {
                this.pace = Pace.HOLD;
            } else {
                this.heading = this.firstOpenHeading(gap.bisectorDegrees());
                if (this.heading == null) {
                    this.pace = Pace.HOLD;
                } else {
                    this.pace = swarmed ? Pace.RUN : Pace.WALK;
                    this.withdrawalIntensity = swarmed ? 1.0F : (float) Mth.clamp(
                            (BACK_OFF_RELEASE_DISTANCE - nearestDistance) / (BACK_OFF_RELEASE_DISTANCE - BACK_OFF_DISTANCE),
                            0.0D, 1.0D);
                }
            }
        }
        boolean shouldSprint = this.pace == Pace.RUN;
        if (this.companion.isSprinting() != shouldSprint) {
            this.companion.setSprinting(shouldSprint);
        }
        this.publishDebugPicture(chasers);
    }

    private void applySteering() {
        if (this.pace == Pace.HOLD || this.heading == null) {
            this.companion.setXxa(0.0F);
            return;
        }
        float yawRadians = this.companion.getYRot() * ((float) Math.PI / 180.0F);
        double sin = Mth.sin(yawRadians);
        double cos = Mth.cos(yawRadians);
        float input = STRAFE_INPUT * this.withdrawalIntensity;
        float forward = (float) ((this.heading.z * cos - this.heading.x * sin) * input);
        float strafe = (float) ((this.heading.x * cos + this.heading.z * sin) * input);
        if (this.companion.getMoveControl() instanceof CompanionMoveControl control) {
            control.strafeAtSpeed(forward, strafe, STRAFE_SPEED_MODIFIER);
        } else {
            this.companion.getMoveControl().strafe(forward, strafe);
        }
    }

    @Nullable
    private Monster nearestChaserWithin(double range) {
        Monster nearest = null;
        double nearestDistanceSqr = range * range;
        for (Monster chaser : this.cachedChasers) {
            double distanceSqr = this.companion.distanceToSqr(chaser);
            if (distanceSqr <= nearestDistanceSqr
                    && chaser.isAlive()
                    && chaser.getTarget() == this.companion
                    && this.companion.getSensing().hasLineOfSight(chaser)) {
                nearestDistanceSqr = distanceSqr;
                nearest = chaser;
            }
        }
        return nearest;
    }

    private List<Monster> liveChasers() {
        List<Monster> live = new ArrayList<>(this.cachedChasers.size());
        for (Monster chaser : this.cachedChasers) {
            if (chaser.isAlive() && chaser.getTarget() == this.companion) {
                live.add(chaser);
            }
        }
        return live;
    }

    private Gap widestGap(List<Monster> chasers, double currentBearing) {
        int count = chasers.size();
        double[] bearings = new double[count];
        double[] halfWidths = new double[count];
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; i++) {
            Monster chaser = chasers.get(i);
            double dx = chaser.getX() - this.companion.getX();
            double dz = chaser.getZ() - this.companion.getZ();
            bearings[i] = bearingDegrees(dx, dz);
            double distance = Math.max(Math.sqrt(dx * dx + dz * dz), CHASER_BLOCKING_RADIUS);
            halfWidths[i] = Math.toDegrees(Math.asin(CHASER_BLOCKING_RADIUS / distance));
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingDouble(index -> bearings[index]));

        Gap best = null;
        double bestScore = -Double.MAX_VALUE;
        for (int slot = 0; slot < count; slot++) {
            int from = order[slot];
            int to = order[(slot + 1) % count];
            double start = bearings[from] + halfWidths[from];
            double end = bearings[to] - halfWidths[to];
            if (slot == count - 1) {
                end += 360.0D;
            }
            double width = end - start;
            double bisector = Mth.positiveModulo(start + width / 2.0D, 360.0D);
            double score = width;
            if (!Double.isNaN(currentBearing) && width > 0.0D && angularDistance(currentBearing, bisector) <= width / 2.0D) {
                score += GAP_SWITCH_MARGIN_DEGREES;
            }
            if (score > bestScore) {
                bestScore = score;
                best = new Gap(bisector, width);
            }
        }
        return best;
    }

    @Nullable
    private Vec3 firstOpenHeading(double bisectorDegrees) {
        NodeEvaluator evaluator = this.companion.getNavigation().getNodeEvaluator();
        PathfindingContext context = evaluator == null ? null : new PathfindingContext(this.companion.level(), this.companion);
        Vec3 best = null;
        int bestOpenSteps = 0;
        for (double offset : CANDIDATE_OFFSETS_DEGREES) {
            double radians = Math.toRadians(bisectorDegrees + offset);
            Vec3 candidate = new Vec3(Math.cos(radians), 0.0D, Math.sin(radians));
            int openSteps = evaluator == null ? LOOKAHEAD_STEPS : this.openStepsAlong(evaluator, context, candidate);
            if (openSteps == LOOKAHEAD_STEPS) {
                return candidate;
            }
            if (openSteps > bestOpenSteps) {
                bestOpenSteps = openSteps;
                best = candidate;
            }
        }
        return best;
    }

    private int openStepsAlong(NodeEvaluator evaluator, PathfindingContext context, Vec3 direction) {
        int y = this.companion.getBlockY();
        int openSteps = 0;
        for (int step = 1; step <= LOOKAHEAD_STEPS; step++) {
            int x = Mth.floor(this.companion.getX() + direction.x * step);
            int z = Mth.floor(this.companion.getZ() + direction.z * step);
            int standingY = standingLevel(evaluator, context, x, y, z);
            if (standingY == Integer.MIN_VALUE) {
                break;
            }
            y = standingY;
            openSteps++;
        }
        return openSteps;
    }

    private static int standingLevel(NodeEvaluator evaluator, PathfindingContext context, int x, int y, int z) {
        PathType flat = evaluator.getPathType(context, x, y, z);
        if (flat == PathType.WALKABLE) {
            return y;
        }
        if (evaluator.getPathType(context, x, y + 1, z) == PathType.WALKABLE
                && context.getPathTypeFromState(x, y + 2, z) == PathType.OPEN) {
            return y + 1;
        }
        if (flat == PathType.OPEN && evaluator.getPathType(context, x, y - 1, z) == PathType.WALKABLE) {
            return y - 1;
        }
        return Integer.MIN_VALUE;
    }

    private void publishDebugPicture(List<Monster> chasers) {
        if (chasers.isEmpty() || !DebugSettings.hasKitingDebugViewers() || !(this.companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        List<Vec3> positions = new ArrayList<>(chasers.size());
        for (Monster chaser : chasers) {
            positions.add(chaser.position());
        }
        DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                serverLevel,
                this.companion,
                DebugSettings::isKitingDebugEnabled,
                new CompanionKitingDebugPayload(
                        this.companion.getId(),
                        positions,
                        this.heading == null ? Vec3.ZERO : this.heading,
                        (float) this.gapBisectorDegrees,
                        (float) this.gapWidthDegrees,
                        this.pace.ordinal(),
                        (float) this.strikeRange(),
                        (float) BACK_OFF_DISTANCE
                )
        );
    }

    private static double bearingDegrees(double dx, double dz) {
        return Mth.positiveModulo(Math.toDegrees(Math.atan2(dz, dx)), 360.0D);
    }

    private static double angularDistance(double a, double b) {
        return Math.abs(Mth.wrapDegrees(a - b));
    }

    private int countChasers() {
        this.refreshReachableChasers();
        return this.cachedChaserCount;
    }

    private boolean hasEnoughChasers() {
        if (this.cachedChaserCount >= SWARM_ENTER_COUNT) {
            return true;
        }
        return this.cachedChaserCount >= WOUNDED_ENTER_COUNT
                && this.companion.isBelowRetreatHealth()
                && this.nearestReachableChaserDistanceSqr <= WOUNDED_ENGAGE_RADIUS * WOUNDED_ENGAGE_RADIUS;
    }

    private void refreshReachableChasers() {
        this.refreshedOnLastCheck = false;
        if (!this.threatSensor.canCheckReachabilityNow()) {
            return;
        }
        long time = this.companion.level().getGameTime();
        if (!this.reachabilityThrottle.ready(time, REACHABILITY_REFRESH_TICKS)) {
            return;
        }
        this.refreshedOnLastCheck = true;

        List<CompanionThreatSensor.ThreatReading> chasing = new ArrayList<>();
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(SWARM_SCAN_RADIUS)) {
            if (reading.hostile().getTarget() == this.companion && !reading.isRangedThreat()) {
                chasing.add(reading);
            }
        }
        chasing.sort(Comparator.comparingDouble(CompanionThreatSensor.ThreatReading::distanceSqr));

        List<Monster> tracked = new ArrayList<>(Math.min(chasing.size(), MAX_TRACKED_CHASERS));
        int count = 0;
        int checked = 0;
        double nearestReachableDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : chasing) {
            if (tracked.size() < MAX_TRACKED_CHASERS) {
                tracked.add(reading.hostile());
            }
            if (checked >= MAX_REACHABILITY_CHECKS_PER_REFRESH) {
                continue;
            }
            checked++;
            if (this.threatSensor.canReachByMelee(reading.hostile())) {
                count++;
                nearestReachableDistanceSqr = Math.min(nearestReachableDistanceSqr, reading.distanceSqr());
            }
        }
        this.cachedChaserCount = count;
        this.cachedChasers = tracked;
        this.nearestReachableChaserDistanceSqr = nearestReachableDistanceSqr;
    }

    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
