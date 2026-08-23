package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.phys.Vec3;

/**
 * Shared crowd/threat-sensing foundation - Peter's own ask, sub-milestone 2/5 of the larger
 * multi-mob combat AI overhaul (follows directly after Health &amp; Resource Management, 1/5).
 * Replaces the ad-hoc, deliberately-temporary Monster-class radius scans
 * CompanionEmergencyRetreatGoal built for itself (its own old countNearbyHostiles()/
 * findThreatCentroid(), both explicitly documented there as stand-ins for this exact class) with
 * a single reusable query surface: classify nearby hostiles, compute a threat-weighted centroid,
 * and find a real escape destination scored by actual separation instead of trusting the first
 * valid candidate DefaultRandomPos.getPosAway() happens to return.
 *
 * A plain, stateless query class - NOT shared state on CompanionEntity the way
 * getInventory()/getStance()/getProfile() are (those are real persisted entity state; this is a
 * cheap, freshly-recomputed-every-call world scan with nothing to persist). Mirrors
 * CompanionHealingConsumption/PathExecutionController's own established shape instead: owned as
 * a field by whichever Goal uses it, constructed directly in that Goal's own constructor - cheap
 * enough that a future Kiting/Trapped-Last-Stand/Surrounded goal can just construct its own
 * instance too, the same way CompanionHealthEatingGoal and CompanionEmergencyRetreatGoal already
 * each construct their own separate CompanionHealingConsumption today.
 *
 * Deliberately stance/profile-agnostic - reports facts about the world only. CombatStance/
 * CombatProfile gating stays each individual Goal's own job (same separation of concerns already
 * established: CompanionRangedAttackGoal gates on CombatProfile itself, CompanionHuntHostilesGoal
 * gates on CombatStance itself - neither pushes that decision down into a shared helper, and
 * neither should this one).
 *
 * Verified against real decompiled source before designing findEscapeDestination() around it
 * (this codebase's own established habit, not a guess): RandomPos.generateRandomPos() - the real
 * internals behind DefaultRandomPos.getPosAway() - already retries internally up to 10 times per
 * call, but purely to reject INVALID destinations (out of bounds/restricted/unstable/pathfinding
 * malus). The pick among valid candidates goes through PathfinderMob.getWalkTargetValue(BlockPos),
 * a hook CompanionEntity never overrides (always 0.0 for every candidate here), so a single
 * external call already just returns whichever valid candidate its own internal loop generated
 * FIRST, with zero regard for how far it actually ends up from any threat. Calling it several
 * times externally and scoring the results ourselves (see findEscapeDestination()) is therefore a
 * real improvement, not a restatement of what vanilla already does internally.
 */
public class CompanionThreatSensor {

    /** Same value as the old CompanionEmergencyRetreatGoal.FLEE_THREAT_SCAN_RADIUS this replaces -
     *  unchanged, since nothing about the MELEE side of that constant was ever the reported
     *  problem; only the ranged side needed to grow (see RANGED_THREAT_RADIUS). 24 already proved
     *  itself across a full session of real multi-zombie retreat testing - no reason to re-tune
     *  what wasn't broken. */
    private static final double MELEE_THREAT_RADIUS = 24.0D;

    /** Wider than MELEE_THREAT_RADIUS specifically to generalize the one real reported bug this
     *  whole class exists to fix: a skeleton standing further out than the old flat 24-block
     *  radius kept landing arrow hits throughout a death spiral because it was never counted into
     *  the flee direction at all. Comfortably beyond a real vanilla skeleton's own ~15-block
     *  default engagement range, but deliberately short of CompanionRangedAttackGoal.ATTACK_RADIUS's
     *  own 50 - that value is tuned for how far THIS companion should proactively snipe (a real
     *  player full-charge range), a different question than how far an enemy archer should still
     *  be treated as actively dangerous enough to steer the flee direction away from. First real
     *  number for this constant - verify/tune against live multi-skeleton testing the same way
     *  every other radius in this feature was tuned, don't treat 32 as final without a real data
     *  point. */
    private static final double RANGED_THREAT_RADIUS = 32.0D;

    /** How many independent DefaultRandomPos.getPosAway() calls findEscapeDestination() scores
     *  against each other - see this class's own doc comment for why external scoring is a real
     *  improvement over vanilla's own internal (validity-only, not quality-scored) retry. 5 gives
     *  up to 50 raw internal candidate evaluations total; each individual evaluation is a cheap
     *  local terrain/malus check, not a real pathfind, so this isn't a meaningfully bigger per-tick
     *  cost than a single call already pays. */
    private static final int ESCAPE_CANDIDATE_ATTEMPTS = 5;

    private final CompanionEntity companion;

    public CompanionThreatSensor(CompanionEntity companion) {
        this.companion = companion;
    }

    /** One classified hostile, snapshotted at scan time - a plain data holder, not itself live
     *  (the hostile's own position can keep changing after this is returned; re-scan for a fresh
     *  read rather than holding one of these across ticks). distanceSqr is measured from the
     *  companion, matching this codebase's own existing squared-distance idiom
     *  (RANGED_PREFERRED_DISTANCE_SQR, distanceToSqr usage throughout) - avoids an unnecessary
     *  sqrt for callers that only need to compare distances, not print them. isRangedThreat is
     *  real vanilla RangedAttackMob classification (verified against decompiled source) - the
     *  same interface CompanionEntity itself implements - deliberately NOT CompanionEntity's
     *  ItemStack-based isMeleeWeapon()/isRangedWeapon() pair: those classify the COMPANION's own
     *  held item for weapon-swap decisions, whereas a hostile's actual ability to attack from
     *  range is a property of the mob TYPE (whether its AI can fire a shot at all), not of
     *  whatever it happens to be holding - RangedAttackMob is the correct signal here, not a
     *  reuse of that unrelated pair. hasLineOfSight is computed now but not yet consumed by any
     *  method below (see findWeightedThreatCentroid()'s own doc for why that's deliberately
     *  deferred, not an oversight) - cheap to compute alongside the rest of the scan, and
     *  immediately useful to a future Kiting/Surrounded consumer without a second scan. */
    public record ThreatReading(Monster hostile, double distanceSqr, boolean isRangedThreat, boolean hasLineOfSight) {
    }

    /**
     * Every Monster within radius blocks of the companion, classified. The general-purpose
     * primitive every other method on this class (and any future consumer) builds on - "how many
     * hostiles are nearby" is just this list's size, matching
     * CompanionEmergencyRetreatGoal's own old countNearbyHostiles() exactly (same Monster.class +
     * boundingBox.inflate(radius) scan, same semantics) - just returning the classified list
     * instead of a bare count so a caller keeps the count for free via .size() without losing the
     * richer per-hostile data new callers (Kiting, Trapped/Last-Stand, Surrounded) will actually
     * want.
     */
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

    /**
     * Unweighted average position of every currently-relevant threat - "relevant" meaning within
     * MELEE_THREAT_RADIUS for a melee-classified hostile, or the wider RANGED_THREAT_RADIUS for a
     * ranged one, generalizing the exact fix already made once directly inside
     * CompanionEmergencyRetreatGoal (see that constant's own history there). Still deliberately a
     * simple centroid, not further weighted by line-of-sight or in-tier distance - a hostile that
     * currently lacks line of sight can regain it the instant the companion starts moving through
     * the flee path itself, so discounting it now would risk under-reacting to a threat about to
     * matter again; that stays a real, consciously deferred next step, not an oversight.
     *
     * @return null if no hostile is within its own tier's radius at all
     */
    @Nullable
    public Vec3 findWeightedThreatCentroid() {
        List<ThreatReading> relevant = this.relevantThreats();
        return averagePosition(relevant);
    }

    /**
     * Finds a real escape destination, scored by actual resulting separation from every currently
     * relevant threat rather than trusting the first valid candidate DefaultRandomPos.getPosAway()
     * happens to return - see this class's own doc comment for why that's a real improvement over
     * today's behavior, not a restated no-op of vanilla's own internal retry. Scores each
     * candidate by its minimum squared distance to any INDIVIDUAL relevant threat (not distance
     * to the centroid) - a candidate that's comfortably far from the centroid ON AVERAGE can
     * still end up regrettably close to one particular flanking hostile the average washes out,
     * and the single nearest threat is what actually lands the next hit, not the group's average
     * position. The centroid still steers WHICH DIRECTION candidates get generated toward
     * (getPosAway only accepts one point to flee away from, not a whole list) - this only changes
     * how the resulting candidates get judged once they exist. Degrades to exactly today's
     * single-hostile behavior when there's only one threat (centroid == nearest-individual-distance
     * in that case, the same target selection as before this class existed).
     *
     * @return null if there is no relevant threat at all (nothing to flee from), or if every
     *         attempt came back null (a real "surrounded, no viable escape spot within range"
     *         case - the caller's own job to decide what to do about that, same as today - see
     *         CompanionEmergencyRetreatGoal's own fleeAbandoned handling, unchanged by this class)
     */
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

    /** Threats within their own tier's radius (RANGED_THREAT_RADIUS for a ranged threat,
     *  MELEE_THREAT_RADIUS for a melee one) - scans at the wider of the two radii once, then
     *  filters per-hostile by its own tier, rather than running two separate world scans. */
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
