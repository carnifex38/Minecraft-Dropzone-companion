package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionThreatSensor;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

/**
 * M4 (Idle Base Life) - Peter's own spec: "night bed-sleeping (time&gt;=13000, scan for an
 * available unoccupied BedBlock within radius, sleep until morning or until hostiles enter)."
 *
 * REWRITTEN from an earlier version that extended real vanilla MoveToBlockGoal (following
 * CatLieOnBedGoal's own precedent for a Goal-based, non-Brain mob using a bed). That inheritance
 * was the wrong call, found during a full review after several rounds of live-tested bugs
 * (offset/drifting position, waking constantly, and eventually getting permanently stuck in the
 * sleeping pose): MoveToBlockGoal is built for a mob that visits a spot, lingers a FEW MINUTES
 * (a hardcoded ~1200-3600 tick "stay budget" is baked into its own canContinueToUse()), then
 * wanders off again - correct for a cat napping on a bed, wrong for "commit to one bed and stay
 * there until a real event fires, potentially ~11000 ticks later." Every fix in that earlier
 * version was another override suppressing one more of that base class's built-in assumptions,
 * and each one opened a new gap elsewhere (the last of which was a real, confirmed bug: re-
 * validating the companion's OWN already-slept-in bed via the same check used to find a NEW bed
 * to walk to, which requires BedBlock.OCCUPIED to be false - except the companion's own bed
 * correctly reads OCCUPIED=true, by itself, so that check silently rejected it every time).
 *
 * Compared directly against how real vanilla Villagers do this (Brain-based, not Goal-based -
 * can't be reused directly, but the DESIGN LESSON transfers): their own SleepInBed behavior is
 * barely 30 lines because the hard parts are split out elsewhere - a villager permanently claims
 * one bed as its real, persistent HOME the first time it needs one, and a separate system walks
 * it there; SleepInBed itself just checks "close enough, still a real unoccupied bed, not too
 * soon after waking" and calls the exact same real startSleeping()/stopSleeping() this class
 * already uses. This class mirrors that same shape as a plain Goal (matching how
 * CompanionDismissalGoal already handles "walk somewhere, then do a real state transition" in
 * this codebase) instead of inheriting a base class built for a different problem - explicit,
 * simple state; no inherited assumptions to fight.
 *
 * ONE bed-validity check (isFreeBed(), below) is used for both finding a new bed AND the one-time
 * moment of committing to sleep in it - occupancy is a genuinely meaningful signal at both of
 * those moments (nobody's using it yet, in either case). It is deliberately NEVER reapplied to
 * re-validate a bed the companion is ALREADY asleep in - companion.isSleeping() alone is trusted
 * as ground truth for that, backed by LivingEntity's own real per-tick safety net
 * (checkBedExists(), runs unconditionally for any LivingEntity) which already wakes the companion
 * on its own if the bed it's in stops being real - nothing here needs to duplicate that check.
 *
 * level.getDayTime() % 24000L is used for the night check rather than vanilla's own
 * Level.isNight() - isNight() unconditionally returns false in any dimension where
 * dimensionType().hasFixedTime() is true (the Nether, the End), so if a player's HomePos is ever
 * set there, isNight() would never fire and sleeping would silently never trigger. The day-time
 * counter itself keeps advancing globally regardless, so the literal modulo check (Peter's own
 * spec'd number) works everywhere.
 */
public class CompanionBedSleepGoal extends Goal {
    private static final long NIGHT_START_TICK = 13000L;
    private static final long DAY_LENGTH_TICKS = 24000L;
    private static final double WALK_SPEED_MODIFIER = 1.0D;
    /** Real vanilla SleepInBed's own "close enough to actually start sleeping" distance
     *  (SleepInBed.checkExtraStartConditions(), confirmed via decompiled source) - reused rather
     *  than inventing a new threshold. */
    private static final double SLEEP_START_DISTANCE = 2.0D;
    private static final double SLEEP_START_DISTANCE_SQR = SLEEP_START_DISTANCE * SLEEP_START_DISTANCE;
    /** Vertical search band around HomePos, matching CatLieOnBedGoal's own real precedent
     *  (verticalSearchStart=-2, verticalSearchRange=6) - a base is usually roughly one level, this
     *  just gives a little slack above and below. */
    private static final int VERTICAL_SEARCH_MIN = -2;
    private static final int VERTICAL_SEARCH_MAX = 6;
    /** How often (ticks) canUse() is allowed to re-scan for a bed when it doesn't find one -
     *  avoids repeating a scan over the full HomeRadius (up to 64 blocks) every single tick while
     *  no bed exists nearby. ~5 seconds, cheap enough not to matter for how quickly a freshly
     *  placed bed gets noticed. */
    private static final int SCAN_INTERVAL_TICKS = 100;
    /** How often (ticks) to re-scan for hostiles while actually asleep - mirrors
     *  CompanionKitingGoal's own ~10-tick refresh cadence (see CompanionThreatSensor's own class
     *  doc) rather than a full Monster AABB scan every tick. */
    private static final int THREAT_CHECK_INTERVAL = 10;
    /** Mirrors real vanilla SleepInBed.COOLDOWN_AFTER_BEING_WOKEN (100 ticks) - avoids rapid
     *  sleep/wake flicker if a threat reading sits right at the scan-radius boundary. */
    private static final int WAKE_COOLDOWN_TICKS = 100;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;
    /** The bed being walked to, or already slept in. Null whenever neither is true. */
    @Nullable
    private BlockPos targetBed;
    private long nextScanAtTick;
    private int threatCheckTimer;
    private long wakeCooldownUntilTick;

    public CompanionBedSleepGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.HOME || !isNight(this.companion.level())) {
            return false;
        }
        if (this.companion.isSleeping()) {
            // Already asleep - including a companion that reloaded already isSleeping()==true
            // (LivingEntity's own generic NBT persistence restores this directly, independent of
            // any Goal - see this class's own doc comment). Just reclaim it; no search needed.
            BlockPos sleepingPos = this.companion.getSleepingPos().orElse(null);
            if (sleepingPos == null) {
                return false;
            }
            // Self-heal a stale foot-anchored sleepingPos (e.g. inherited from a save made before
            // headPartOf() existed, or from reclaiming a companion that fell asleep on an older
            // build tonight) - the renderer always reads the companion's OWN real sleepingPos/
            // pose directly, never anything tracked here, so correcting only this Goal's own
            // targetBed field wouldn't fix the visual offset. Re-anchoring via startSleeping() is
            // required, and is safe here specifically because headPartOf() only ever moves within
            // the SAME physical bed (foot -> its own head) - BedBlock.OCCUPIED is shared/mirrored
            // between a bed's two halves (confirmed via decompiled BedBlock.updateShape()), so
            // this isn't "abandoning" one bed's occupied flag for a different one.
            BlockPos correctedPos = headPartOf(this.companion.level(), sleepingPos);
            if (!correctedPos.equals(sleepingPos)) {
                this.companion.startSleeping(correctedPos);
                if (DebugSettings.isCombatDebugEnabled()) {
                    Dropzone.LOGGER.info("[dropzone] companion bedSleep: corrected stale foot-anchored sleepingPos {} -> {}", sleepingPos, correctedPos);
                }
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
        return this.targetBed != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getMode() != CompanionMode.HOME || !isNight(this.companion.level())) {
            return false;
        }
        if (this.companion.isSleeping()) {
            if (--this.threatCheckTimer <= 0) {
                this.threatCheckTimer = THREAT_CHECK_INTERVAL;
                // Real bug Peter reported: an earlier version woke on ANY Monster anywhere within
                // HomeRadius, with zero regard for whether it was actually aware of / approaching
                // the companion - at night that's routinely a zombie that just spawned in a
                // nearby cave or behind a wall. hasLineOfSight (already computed for free by
                // scanThreats() itself) is the correct signal for "genuinely visible/approaching"
                // vs. "technically within the radius somewhere" - matches Peter's own spec
                // wording ("until hostiles enter") much more closely than raw presence did.
                boolean visibleThreat = this.threatSensor.scanThreats(this.companion.getHomeRadius()).stream()
                        .anyMatch(CompanionThreatSensor.ThreatReading::hasLineOfSight);
                if (visibleThreat) {
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info("[dropzone] companion bedSleep: visible threat detected, waking");
                    }
                    return false;
                }
            }
            return true;
        }
        // Still walking there.
        return this.targetBed != null;
    }

    @Override
    public void start() {
        this.threatCheckTimer = THREAT_CHECK_INTERVAL;
        if (this.companion.isSleeping() || this.targetBed == null) {
            // Already there (the reload-reclaim case above) - nothing to walk to.
            return;
        }
        this.companion.getNavigation().moveTo(
                this.targetBed.getX() + 0.5D, this.targetBed.getY() + 1D, this.targetBed.getZ() + 0.5D, WALK_SPEED_MODIFIER
        );
    }

    @Override
    public void tick() {
        if (this.companion.isSleeping() || this.targetBed == null) {
            // Nothing to do while actually asleep - no navigation, no re-validation. See this
            // class's own doc comment for why re-checking the bed here would be wrong (it
            // correctly reads OCCUPIED=true by now, by the companion itself).
            return;
        }
        if (this.companion.distanceToSqr(Vec3.atCenterOf(this.targetBed)) <= SLEEP_START_DISTANCE_SQR) {
            // Arrived. Re-check the bed is still genuinely free RIGHT NOW (occupancy is a
            // meaningful signal at this one moment - nobody's using it yet) rather than trusting
            // whatever findNearbyBed() saw when the walk started, real time ago.
            if (isFreeBed(this.companion.level(), this.targetBed)) {
                this.companion.startSleeping(this.targetBed);
                if (DebugSettings.isCombatDebugEnabled()) {
                    Dropzone.LOGGER.info("[dropzone] companion bedSleep: started sleeping at {}", this.targetBed);
                }
            } else {
                this.targetBed = null;
            }
            return;
        }
        if (this.companion.getNavigation().isDone()) {
            // Path was lost or never fully completed (mirrors CompanionDismissalGoal's own real
            // retry precedent for the same kind of transient pathing hiccup) - try again.
            this.companion.getNavigation().moveTo(
                    this.targetBed.getX() + 0.5D, this.targetBed.getY() + 1D, this.targetBed.getZ() + 0.5D, WALK_SPEED_MODIFIER
            );
        }
    }

    @Override
    public void stop() {
        if (this.companion.isSleeping()) {
            this.companion.stopSleeping();
            this.wakeCooldownUntilTick = this.companion.level().getGameTime() + WAKE_COOLDOWN_TICKS;
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] companion bedSleep: stopped sleeping (still night={})", isNight(this.companion.level()));
            }
        }
        this.companion.getNavigation().stop();
        this.targetBed = null;
    }

    private static boolean isNight(Level level) {
        return level.getDayTime() % DAY_LENGTH_TICKS >= NIGHT_START_TICK;
    }

    /** A real, currently-unoccupied bed - Peter's own spec word "available." Real isBed() check
     *  (the same NeoForge-patched one LivingEntity.startSleeping() itself gates on internally)
     *  rather than a raw BlockTags.BEDS check alone - correctly defers to a modded bed's own
     *  isBed() override, if any. */
    private boolean isFreeBed(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.BEDS) && !state.getValue(BedBlock.OCCUPIED) && state.isBed(level, pos, this.companion);
    }

    /** Peter's own report ("offset on the bed") traced to a real, precise cause: a two-block bed
     *  has independent FOOT and HEAD halves, and vanilla ALWAYS sleeps anchored to the HEAD half -
     *  confirmed via decompiled BedBlock.useWithoutItem(), which explicitly normalizes to the head
     *  (pos.relative(FACING)) before calling Player.startSleepInBed(pos), even when the FOOT half
     *  is the one actually clicked. LivingEntityRenderer's own sleep-pose render offset (the
     *  translate that visually spans the whole bed from a single anchor point) is calibrated
     *  assuming this same head-anchoring. findNearbyBed()'s scan has no reason to prefer one half
     *  over the other on its own (both independently satisfy isFreeBed()) - normalizing here,
     *  once, right before returning a match, is simpler and more robust than trying to bias the
     *  scan itself toward head blocks. */
    private static BlockPos headPartOf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(BedBlock.FACING));
    }

    /** Plain bounded scan centered on HomePos (not the companion's own current position - Home is
     *  the stable anchor; the companion's own position can drift anywhere within HomeRadius while
     *  wandering) at the LIVE HomeRadius, read fresh on every call - unlike the earlier
     *  MoveToBlockGoal-based version, there's no constructor-time-fixed search size to go stale
     *  when the player drags the radius slider. Early-returns on the first match; throttled by
     *  SCAN_INTERVAL_TICKS above so the worst case (a large HomeRadius with no bed anywhere) isn't
     *  repeated every tick. */
    @Nullable
    private BlockPos findNearbyBed() {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        if (homePos.isEmpty()) {
            return null;
        }
        BlockPos home = homePos.get();
        int radius = this.companion.getHomeRadius();
        Level level = this.companion.level();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = VERTICAL_SEARCH_MIN; dy <= VERTICAL_SEARCH_MAX; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.setWithOffset(home, dx, dy, dz);
                    if (isFreeBed(level, cursor)) {
                        return headPartOf(level, cursor.immutable());
                    }
                }
            }
        }
        return null;
    }
}
