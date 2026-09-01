package com.dorosz.dropzone.ai.mining;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.MiningTask;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;
import com.dorosz.dropzone.worksite.BranchGeometry;
import com.dorosz.dropzone.worksite.QuarryGeometry;
import com.dorosz.dropzone.worksite.StaircaseMaterials;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class CompanionMiningController {
    private CompanionMiningController() {}

    public static final int[] SEARCH_RADIUS_STEPS = {16, 32, 48, 64};

    private static final TagKey<Item> ORES_TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final Direction[] FACES = Direction.values();
    private static final int SEARCH_HEIGHT_SPAN = 8;
    private static final int MAX_BLOCKS_PER_SCAN = 400_000;
    private static final long MAX_SCAN_NANOS = 3_000_000L;
    private static final int DEADLINE_CHECK_INTERVAL = 512;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double MINE_RANGE = 5.0D;
    private static final double MINE_RANGE_SQR = MINE_RANGE * MINE_RANGE;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    private static final int STUCK_WARNING_TICKS = 40;
    private static final int MAX_REACHABILITY_CHECKS = 5;
    private static final int DEBUG_PACKET_INTERVAL_TICKS = 5;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;

    public static boolean isActive(CompanionEntity companion) {
        if (currentTask(companion) != MiningTask.SCOUT) {
            return false;
        }
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        CompanionMiningState state = companion.getMiningState();
        BlockPos target = state.targetPos();
        if (target != null) {
            if (isStillValidTarget(companion, target)) {
                return true;
            }
            state.clearTarget();
        }
        Optional<BlockPos> found = findTarget(companion, serverLevel);
        if (found.isPresent()) {
            // findStaircaseBuildTarget already calls setBuildTarget itself, pairing the position with
            // the block state it's expected to become - state.targetPos() is guaranteed null on every
            // other path through here (this is only reached once the block above cleared it, or it
            // was never set), so a match here means exactly that, and calling the plain setTarget
            // again would null buildExpectedState right back out, since setTarget always does that
            // unconditionally. A real, reproduced bug: this made every staircase target look invalid
            // the instant after being found, since isStillValidBranchBuildTarget treats a null
            // buildExpectedState as invalid - an infinite find-then-immediately-drop loop.
            if (!found.get().equals(state.targetPos())) {
                state.setTarget(found.get());
            }
            return true;
        }
        // No target available right now, but a Tunnel site is still actively claimed - this means
        // findTunnelTarget was merely blocked (e.g. by a not-yet-loaded chunk further down the dig),
        // not that the tunnel is finished. Reporting "not active" here would make CompanionJobGoal
        // release control and, if breaks are enabled, immediately start one - walking the companion
        // away from the site and right back into the same situation on return. Holding control and
        // simply doing nothing this tick (tick() already no-ops with no target set) lets it wait in
        // place for the block instead.
        return state.activeSitePos() != null;
    }

    public static void onGainControl(CompanionEntity companion) {

    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        CompanionMiningState state = companion.getMiningState();
        BranchBuildState build = state.branchBuildState();
        if (build != null && build.isWithdrawing()) {
            int ticks = build.incrementWithdrawTicks();
            if (StaircaseSupplyController.tick(companion, ticks, build::setMaterial)) {
                build.setWithdrawing(false);
                build.setLastWithdrawAttemptTick(serverLevel.getGameTime());
            }
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }
        QuarryDigState quarry = state.quarryDigState();
        if (quarry != null && quarry.trip() != QuarryDigState.Trip.NONE) {
            QuarryDigState.Trip trip = quarry.trip();
            int ticks = quarry.incrementTripTicks();
            boolean tripOver = trip == QuarryDigState.Trip.WITHDRAWING
                    ? StaircaseSupplyController.tick(companion, ticks, quarry::setMaterial)
                    : CompanionBreakController.tickDepositTrip(companion, ticks);
            if (tripOver) {
                if (trip == QuarryDigState.Trip.WITHDRAWING) {
                    quarry.setLastWithdrawAttemptTick(serverLevel.getGameTime());
                } else {
                    quarry.setLastDepositAttemptTick(serverLevel.getGameTime());
                }
                quarry.setTrip(QuarryDigState.Trip.NONE);
            }
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }
        BlockPos target = state.targetPos();
        if (target == null) {
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }
        if (!isStillValidTarget(companion, target)) {
            if (state.activeSitePos() != null) {
                Dropzone.LOGGER.info("{} {} target {} became invalid mid-approach, dropping it", logPrefix(state), companion.getUUID(), target);
            }
            state.clearTarget();
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }

        double distanceSqr = companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(target));
        if (distanceSqr > MINE_RANGE_SQR) {
            int ticks = state.incrementApproachTicks();
            if (companion.getNavigation().isDone()) {
                BlockPos navTarget = approachDestination(companion, serverLevel, target);
                // A waypoint equal to the companion's own current position means "already arrived
                // here" - trivially "reachable" (canReach() is true for a zero-length path to
                // yourself), but walking somewhere you already are makes no further progress. A live
                // report found exactly this: the companion parked at a fallback waypoint that was
                // its own position, with the real target still several blocks away and out of range,
                // logging an identical "reachable" line forever. Treated the same as unreachable
                // below, so stuck-recovery digging gets a chance instead of idling in place.
                boolean alreadyThere = navTarget.equals(companion.blockPosition());
                Path path = alreadyThere ? null : companion.getNavigation().createPath(navTarget, 0);
                boolean reachable = !alreadyThere && path != null && path.canReach();
                if (state.activeSitePos() != null) {
                    Dropzone.LOGGER.info(
                            "{} {} approaching target {} via waypoint {} (distance {}) from {} reachable={} alreadyThere={}",
                            logPrefix(state), companion.getUUID(), target, navTarget, Math.sqrt(distanceSqr),
                            companion.blockPosition(), reachable, alreadyThere
                    );
                }
                if (reachable) {
                    companion.getNavigation().moveTo(path, SPEED_MODIFIER);
                } else {
                    state.markUnreachableThisApproach();
                    if (!tryDigTowardStuckTarget(companion, serverLevel, target)) {
                        // No walkable route to the waypoint, and nothing adjacent worth digging
                        // through either (already tried, or genuinely nothing solid nearby) - fall
                        // back to the best-effort move so the existing timeout below still eventually
                        // recovers it.
                        companion.getNavigation().moveTo(navTarget.getX() + 0.5D, navTarget.getY() + 0.5D, navTarget.getZ() + 0.5D, SPEED_MODIFIER);
                    }
                }
            }
            companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
            publishMiningDebug(companion, serverLevel, target, ticks >= STUCK_WARNING_TICKS);
            if (ticks >= APPROACH_TIMEOUT_TICKS) {
                if (state.activeSitePos() != null) {
                    Dropzone.LOGGER.info("{} {} approach to {} timed out after {} ticks, marking failed", logPrefix(state), companion.getUUID(), target, ticks);
                }
                // A long but genuinely healthy walk toward a far target never needs digging either,
                // so "never dug" alone would misfire on it - only treat this as "truly stuck", not
                // just "slow", once the approach was also actually found unreachable at some point.
                boolean genuinelyStuck = state.everUnreachableThisApproach() && !state.stuckRecoveryDugThisApproach();
                state.failedTargets().recordFailure(target);
                state.clearTarget();
                tryRecoverFromBeingLost(companion, state, genuinelyStuck);
            }
            return;
        }

        publishMiningDebug(companion, serverLevel, target, false);
        boolean mined = tryMineBlock(companion, serverLevel, target);
        state.clearTarget();
        if (!mined) {
            if (state.activeSitePos() != null) {
                Dropzone.LOGGER.info("{} {} failed to mine {} (tryMineTunnelBlock returned false)", logPrefix(state), companion.getUUID(), target);
            }
            state.failedTargets().recordFailure(target);
            return;
        }
        // Same reasoning as the matching check in isActive() - findStaircaseBuildTarget may have
        // already paired the returned position with its own expected block state via setBuildTarget,
        // and re-setting it here with the plain setTarget would null that pairing straight back out.
        Optional<BlockPos> next = findTarget(companion, serverLevel);
        if (next.isPresent() && !next.get().equals(state.targetPos())) {
            state.setTarget(next.get());
        }
    }

    private static String logPrefix(CompanionMiningState state) {
        WorkSiteJobType task = state.activeSiteTask();
        return task == null ? "[dropzone-worksite]" : "[dropzone-" + task.name().toLowerCase() + "]";
    }

    /**
     * Every approach-timeout recovery so far (waypoints, stuck-recovery digging) assumes the
     * companion is still somewhere sane within the site it's digging - a reasonable assumption right
     * up until it isn't. A live report found it 14 blocks straight down from where it should have
     * been, having fallen through a natural cave its own digging happened to expose (nothing in this
     * mod checks for solid ground below a cell before mining it - an accepted risk of always breaking
     * through, not a new one). From down there, every remaining scan target just times out the same
     * way, since none of the custom waypoint machinery has any notion of "climb back up first."
     * <p>
     * Rather than trying to solve "find a route back through arbitrary terrain" with more custom
     * geometry, this hands the problem to vanilla pathfinding directly: a straight, unrestricted
     * {@code moveTo} toward the site's own marker, which was already confirmed reachable once at
     * claim time. Vanilla pathfinding is perfectly capable of navigating real, connected cave terrain
     * on its own - the custom waypoint system exists only because a raw target can be sealed in solid
     * rock, which the marker itself never is.
     * <p>
     * Fires purely on {@code genuinelyStuck} - the timed-out approach was both found unreachable at
     * some point *and* stuck-recovery digging never managed to dig anything the whole time (see
     * {@link CompanionMiningState#everUnreachableThisApproach()} and
     * {@link CompanionMiningState#stuckRecoveryDugThisApproach()} for why it takes both, not either
     * alone). Deliberately not gated on distance from the site at all, even as an alternative
     * trigger: an earlier version fired whenever the companion was simply far from the marker
     * regardless of {@code genuinelyStuck}, which sounded right for the original cave-fall report but
     * turned out to misfire constantly on any multi-floor site - floor 2 and below are routinely well
     * past a "far from the marker" distance under completely normal, healthy digging, so a plain
     * distance trigger kept yanking a perfectly fine companion back to the surface mid-floor. Both
     * cave-fall reports that motivated this method in the first place (14 blocks down, and a second
     * only 9 blocks away) were also independently {@code genuinelyStuck}, so that signal alone already
     * covers them without the false positives distance added.
     */
    private static void tryRecoverFromBeingLost(CompanionEntity companion, CompanionMiningState state, boolean genuinelyStuck) {
        if (!genuinelyStuck) {
            return;
        }
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return;
        }
        double distSqr = companion.blockPosition().distSqr(sitePos);
        Dropzone.LOGGER.info(
                "{} {} is genuinely stuck {} away from its own site - attempting a direct path back to {}",
                logPrefix(state), companion.getUUID(), Math.sqrt(distSqr), sitePos
        );
        companion.getNavigation().moveTo(sitePos.getX() + 0.5D, sitePos.getY() + 0.5D, sitePos.getZ() + 0.5D, SPEED_MODIFIER);
    }

    /**
     * Scout's targets are always naturally exposed, so a straight-line approach toward one is
     * always a real, walkable route. A Tunnel or Branch target has no such guarantee - it may be
     * sealed in unbroken rock with no open face yet - so approaching it uses
     * {@link TunnelGeometry#approachWaypoint}/{@link BranchGeometry#approachWaypoint} instead of the
     * raw target, keeping the companion inside the site it is actually digging rather than finding
     * some technically-closer route around or over the terrain above it.
     */
    private static BlockPos approachDestination(CompanionEntity companion, ServerLevel level, BlockPos target) {
        CompanionMiningState state = companion.getMiningState();
        WorkSiteJobType task = state.activeSiteTask();
        BranchBuildState build = state.branchBuildState();
        if (task == WorkSiteJobType.BRANCH && build != null && build.phase() == BranchBuildState.Phase.BUILDING) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.BRANCH);
            return site == null ? target : BranchGeometry.staircaseApproachWaypoint(site, level, target);
        }
        if (task == WorkSiteJobType.TUNNEL) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.TUNNEL);
            return site == null ? target : TunnelGeometry.approachWaypoint(site, target);
        }
        if (task == WorkSiteJobType.BRANCH) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.BRANCH);
            return site == null ? target : BranchGeometry.approachWaypoint(site, level, companion.blockPosition(), target);
        }
        QuarryDigState quarry = state.quarryDigState();
        if (task == WorkSiteJobType.QUARRY && quarry != null && quarry.phase() == QuarryDigState.Phase.BUILDING) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.QUARRY);
            return site == null ? target : QuarryGeometry.staircaseApproachWaypoint(site, target);
        }
        if (task == WorkSiteJobType.QUARRY) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.QUARRY);
            return site == null ? target : QuarryGeometry.approachWaypoint(site, level, target);
        }
        return target;
    }

    public static void onLoseControl(CompanionEntity companion) {
        CompanionMiningState state = companion.getMiningState();
        if (state.activeSitePos() != null) {
            Dropzone.LOGGER.info(
                    "{} {} onLoseControl while site {} still active (mode={}, breaksEnabled={}, onBreak={})",
                    logPrefix(state), companion.getUUID(), state.activeSitePos(), companion.getMode(), companion.isBreaksEnabled(), companion.isOnBreak()
            );
        }
        state.clearTarget();
    }

    private static void publishMiningDebug(CompanionEntity companion, ServerLevel serverLevel, BlockPos target, boolean stuck) {
        if (!DebugSettings.hasMiningDebugViewers()) {
            return;
        }
        if (serverLevel.getGameTime() % DEBUG_PACKET_INTERVAL_TICKS != 0) {
            return;
        }
        if (target != null) {
            DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel, companion, DebugSettings::isMiningDebugEnabled,
                    new CompanionMiningDebugPayload(companion.getId(), target, stuck)
            );
        } else {
            DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel, companion, DebugSettings::isMiningDebugEnabled,
                    new CompanionMiningDebugClearPayload(companion.getId())
            );
        }
    }

    public static void debugReset(CompanionEntity companion) {
        companion.getMiningState().reset();
    }

    public static int searchRadiusBlocks(CompanionEntity companion) {
        int[] sliders = companion.getWorkJobSettings(WorkJob.MINING).sliderIndices();
        int index = sliders.length > 0
                ? Mth.clamp(sliders[0], 0, SEARCH_RADIUS_STEPS.length - 1)
                : SEARCH_RADIUS_STEPS.length / 2;
        return SEARCH_RADIUS_STEPS[index];
    }

    private static MiningTask currentTask(CompanionEntity companion) {
        int fieldIndex = companion.getWorkJobSettings(WorkJob.MINING).fieldIndex();
        MiningTask[] tasks = MiningTask.values();
        return tasks[Mth.clamp(fieldIndex, 0, tasks.length - 1)];
    }

    private static final int FREE_ROAM_TOGGLE_INDEX = 0;

    private static Optional<BlockPos> findTarget(CompanionEntity companion, ServerLevel serverLevel) {
        Optional<BlockPos> tunnelTarget = findTunnelTarget(companion, serverLevel);
        if (tunnelTarget.isPresent()) {
            return tunnelTarget;
        }
        Optional<BlockPos> branchTarget = findBranchTarget(companion, serverLevel);
        if (branchTarget.isPresent()) {
            return branchTarget;
        }
        Optional<BlockPos> quarryTarget = findQuarryTarget(companion, serverLevel);
        if (quarryTarget.isPresent()) {
            return quarryTarget;
        }
        if (!isFreeRoamMiningEnabled(companion)) {
            return Optional.empty();
        }
        return findScoutTarget(companion);
    }

    /**
     * Defaults to enabled (matching every companion that predates this toggle, whose stored
     * settings have no entry for it) so a companion can be told to only ever work claimed Work
     * Sites and otherwise idle at home, rather than always wandering off after loose ore.
     */
    private static boolean isFreeRoamMiningEnabled(CompanionEntity companion) {
        boolean[] toggles = companion.getWorkJobSettings(WorkJob.MINING).taskToggles();
        return FREE_ROAM_TOGGLE_INDEX >= toggles.length || toggles[FREE_ROAM_TOGGLE_INDEX];
    }

    private static Optional<BlockPos> findTunnelTarget(CompanionEntity companion, ServerLevel level) {
        CompanionMiningState state = companion.getMiningState();
        // findTunnelTarget and findBranchTarget both run unconditionally on every dispatch cycle, one
        // right after the other - if a companion's active claim already belongs to the OTHER job type,
        // resolving it here against the wrong expectedTask would make resolveActiveSite treat a
        // perfectly healthy claim as "the site's task changed out from under me" and release it, only
        // for the other method to immediately re-discover and re-claim the same site a moment later.
        // A real, reproduced bug: a Branch claim got released and re-claimed over a hundred times in a
        // few seconds this way, both stalling the companion's own approach (every wrong-type tick
        // dropped the in-flight target and fell back to raw, waypoint-less navigation) and generating
        // enough repeated scans/log lines per tick to visibly stutter the game.
        if (state.activeSiteTask() != null && state.activeSiteTask() != WorkSiteJobType.TUNNEL) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.TUNNEL);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkSiteJobType.TUNNEL, companion.getWorkRadius()
            );
            if (found.isEmpty()) {
                return Optional.empty();
            }
            if (!found.get().tryClaim(companion)) {
                if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                    Dropzone.LOGGER.info(
                            "[dropzone-tunnel] {} found site at {} but failed to claim it (already claimed by someone else)",
                            companion.getUUID(), found.get().getBlockPos()
                    );
                }
                return Optional.empty();
            }
            site = found.get();
            state.setActiveSite(site.getBlockPos(), WorkSiteJobType.TUNNEL);
            Dropzone.LOGGER.info(
                    "[dropzone-tunnel] {} claimed site at {} (width={}, height={}, length={}, offsetForward={}, offsetSide={}, offsetVertical={})",
                    companion.getUUID(), site.getBlockPos(), site.width(), site.height(), site.length(),
                    site.offsetForward(), site.offsetSide(), site.offsetVertical()
            );
            // A cheap one-time probe at claim time, not a gate on claiming: a site built into a
            // cliff face or otherwise awkward to walk to is still a legitimate site (there may be
            // no better spot for it), so this only warns rather than refusing the claim. It exists
            // so a genuinely bad approach shows up in the log immediately, instead of only being
            // visible later as a companion appearing to wander oddly on someone's screen with no
            // obvious cause.
            // Deliberately probes origin() itself, not approachWaypoint(origin()) - stepping back
            // one block from the first mining position lands exactly on the marker's own block
            // whenever offsetForward is at its default/minimum value of 1, and the marker block
            // isn't something a companion can ever path onto, which made an earlier version of
            // this check fire as a false "unreachable" on nearly every default-configured site.
            // origin() itself carries no such risk: it's always at least one block clear of the
            // marker, and probing a solid, not-yet-mined block this way is the same pattern Scout
            // already uses successfully against ore targets in isReachable() below.
            BlockPos firstMiningPosition = TunnelGeometry.origin(site);
            if (!isReachableByPath(companion, firstMiningPosition)) {
                Dropzone.LOGGER.warn(
                        "[dropzone-tunnel] {} claimed site at {} but its first mining position {} looks unreachable "
                                + "from here - the approach may need an easier path or the site may need relocating",
                        companion.getUUID(), site.getBlockPos(), firstMiningPosition
                );
            }
        } else {
            site.renewClaim(companion);
        }

        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(
                site, level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        );
        boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            // FOUND and COMPLETE are each logged every time - FOUND is one line per mined block
            // (never spammy), and COMPLETE only ever fires once per claim (it immediately releases
            // the claim right below, so the next call re-discovers from scratch rather than hitting
            // COMPLETE again on repeat). Only a recurring BLOCKED_* result, which isActive() can
            // re-run every tick while there is no current target, is sampled every 100 ticks (5s)
            // instead of logged every time - a distinction an earlier version of this log line got
            // wrong, sampling COMPLETE too and hiding a real claim/release/reclaim loop as a result.
            Dropzone.LOGGER.info("[dropzone-tunnel] {} scan at site {} -> {} {}", companion.getUUID(), site.getBlockPos(), scan.outcome(), scan.pos());
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            site.markComplete();
            site.release(companion);
            state.clearActiveSite();
        }
        // BLOCKED_BY_UNLOADED_CHUNK and BLOCKED_BY_RECENT_FAILURE both deliberately fall through
        // without releasing the claim or clearing activeSitePos - the tunnel isn't finished, the
        // scan just couldn't return a target this time, and should simply be retried shortly
        // (once that ground loads, or once the failed position's cooldown expires).
        return scan.position();
    }

    /**
     * Structurally mirrors {@link #findTunnelTarget} - same claim/probe/scan/release lifecycle,
     * just against {@link WorkSiteJobType#BRANCH} sites and {@link BranchGeometry}'s own scan. The
     * claim-time probe target is {@code TunnelGeometry.origin(site)}, identical to
     * {@code BranchGeometry.floorOrigin(site, 0)} - the same entrance point Tunnel already probes
     * successfully, so no new probe target is needed.
     */
    private static Optional<BlockPos> findBranchTarget(CompanionEntity companion, ServerLevel level) {
        CompanionMiningState state = companion.getMiningState();
        // See the matching guard in findTunnelTarget for why this can't just call resolveActiveSite
        // unconditionally - a companion whose active claim is a Tunnel site must not have this method
        // resolve it against WorkSiteJobType.BRANCH and release it as a false "task changed" mismatch.
        if (state.activeSiteTask() != null && state.activeSiteTask() != WorkSiteJobType.BRANCH) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.BRANCH);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkSiteJobType.BRANCH, companion.getWorkRadius()
            );
            if (found.isEmpty()) {
                return Optional.empty();
            }
            if (!found.get().tryClaim(companion)) {
                if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                    Dropzone.LOGGER.info(
                            "[dropzone-branch] {} found site at {} but failed to claim it (already claimed by someone else)",
                            companion.getUUID(), found.get().getBlockPos()
                    );
                }
                return Optional.empty();
            }
            site = found.get();
            state.setActiveSite(site.getBlockPos(), WorkSiteJobType.BRANCH);
            Dropzone.LOGGER.info(
                    "[dropzone-branch] {} claimed site at {} (width={}, height={}, length={}, offsetForward={}, offsetSide={}, offsetVertical={}, floorCount={}, branchesPerFloor={})",
                    companion.getUUID(), site.getBlockPos(), site.width(), site.height(), site.length(),
                    site.offsetForward(), site.offsetSide(), site.offsetVertical(), site.floorCount(), site.branchesPerFloor()
            );
            BlockPos firstMiningPosition = TunnelGeometry.origin(site);
            if (!isReachableByPath(companion, firstMiningPosition)) {
                Dropzone.LOGGER.warn(
                        "[dropzone-branch] {} claimed site at {} but its first mining position {} looks unreachable "
                                + "from here - the approach may need an easier path or the site may need relocating",
                        companion.getUUID(), site.getBlockPos(), firstMiningPosition
                );
            }
        } else {
            site.renewClaim(companion);
        }

        // A single floor has no staircase to build (nothing to descend to) - dig it in one pass and
        // release exactly like a Tunnel does. Otherwise: per an explicit design decision, the
        // staircase's own 3x3 footprint is the *only* place a floor is ever dug through, so a floor's
        // shaft/branches are dug, then that floor's own staircase segment is built immediately (the
        // companion walks down through what it just built to reach the next floor), before the next
        // floor's shaft is ever touched. BranchBuildState.floorIndex tracks which floor is currently
        // active, so it has to exist from the very first tick, not just once digging finishes.
        if (site.floorCount() <= 1) {
            TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(
                    site, level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
            );
            boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                    || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
            if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                Dropzone.LOGGER.info("[dropzone-branch] {} scan at site {} -> {} {}", companion.getUUID(), site.getBlockPos(), scan.outcome(), scan.pos());
            }
            if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
                site.markComplete();
                site.release(companion);
                state.clearActiveSite();
                return Optional.empty();
            }
            return scan.position();
        }

        BranchBuildState build = state.branchBuildState();
        if (build == null) {
            build = new BranchBuildState();
            state.setBranchBuildState(build);
        }
        if (build.phase() == BranchBuildState.Phase.BUILDING) {
            return findStaircaseBuildTarget(companion, level, site, state, build);
        }
        return findFloorDigTarget(companion, level, site, state, build);
    }

    /**
     * Digs one floor's own shaft chamber and branch tunnels - once that floor reports complete,
     * moves straight into building that same floor's own staircase segment (no wasted idle tick).
     */
    private static Optional<BlockPos> findFloorDigTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, CompanionMiningState state, BranchBuildState build
    ) {
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPositionForFloor(
                site, build.floorIndex(), level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        );
        boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            Dropzone.LOGGER.info(
                    "[dropzone-branch] {} floor {} scan at site {} -> {} {}",
                    companion.getUUID(), build.floorIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
            );
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            build.setPhase(BranchBuildState.Phase.BUILDING);
            return findStaircaseBuildTarget(companion, level, site, state, build);
        }
        return scan.position();
    }

    /**
     * Runs once {@link #findFloorDigTarget} sees the current floor's own shaft/branches report
     * complete - picks a material (withdrawing from the home chest first if cargo has none), then
     * delegates to {@link BranchGeometry#findNextIncompleteStaircaseCellForFloor} for that floor's
     * own segment only. Once a floor's own segment is done, either the whole site is finished (this
     * was the last floor) or the companion moves straight on to the next floor's own dig target.
     */
    private static Optional<BlockPos> findStaircaseBuildTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, CompanionMiningState state, BranchBuildState build
    ) {
        if (build.isWithdrawing()) {
            return Optional.empty();
        }
        if (build.material() == null) {
            Optional<Block> selected = StaircaseMaterials.selectMaterial(companion);
            if (selected.isEmpty()) {
                if (isWithdrawOnCooldown(level, build.lastWithdrawAttemptTick())) {
                    return Optional.empty();
                }
                Dropzone.LOGGER.info(
                        "[dropzone-branch] {} has no staircase-building material at site {}, heading to its home chest",
                        companion.getUUID(), site.getBlockPos()
                );
                build.setWithdrawing(true);
                return Optional.empty();
            }
            build.setMaterial(selected.get());
            Dropzone.LOGGER.info("[dropzone-branch] {} selected {} to build the staircase at site {}", companion.getUUID(), selected.get(), site.getBlockPos());
        }

        BranchGeometry.StaircaseScanResult scan = BranchGeometry.findNextIncompleteStaircaseCellForFloor(
                site, build.floorIndex(), level, companion.blockPosition(), build.material(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        );
        boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            Dropzone.LOGGER.info(
                    "[dropzone-branch] {} floor {} staircase scan at site {} -> {} {}",
                    companion.getUUID(), build.floorIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
            );
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            if (build.floorIndex() >= site.floorCount() - 1) {
                site.markComplete();
                site.release(companion);
                state.clearActiveSite();
                return Optional.empty();
            }
            build.setFloorIndex(build.floorIndex() + 1);
            build.setPhase(BranchBuildState.Phase.DIGGING);
            return findFloorDigTarget(companion, level, site, state, build);
        }
        if (scan.outcome() != TunnelGeometry.ScanOutcome.FOUND) {
            return Optional.empty();
        }
        // The cell might still need digging out (native terrain) before it can be placed into - only
        // a cell that's already air is actually blocked on material right now.
        if (level.getBlockState(scan.pos()).isAir() && !hasMaterial(companion, build.material())) {
            if (isWithdrawOnCooldown(level, build.lastWithdrawAttemptTick())) {
                return Optional.empty();
            }
            build.setWithdrawing(true);
            return Optional.empty();
        }
        state.setBuildTarget(scan.pos(), scan.expectedState());
        return Optional.of(scan.pos());
    }

    private static Optional<BlockPos> findQuarryTarget(CompanionEntity companion, ServerLevel level) {
        CompanionMiningState state = companion.getMiningState();
        if (state.activeSiteTask() != null && state.activeSiteTask() != WorkSiteJobType.QUARRY) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.QUARRY);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkSiteJobType.QUARRY, companion.getWorkRadius()
            );
            if (found.isEmpty()) {
                return Optional.empty();
            }
            if (!found.get().tryClaim(companion)) {
                if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                    Dropzone.LOGGER.info(
                            "[dropzone-quarry] {} found site at {} but failed to claim it (already claimed by someone else)",
                            companion.getUUID(), found.get().getBlockPos()
                    );
                }
                return Optional.empty();
            }
            site = found.get();
            state.setActiveSite(site.getBlockPos(), WorkSiteJobType.QUARRY);
            Dropzone.LOGGER.info(
                    "[dropzone-quarry] {} claimed site at {} (width={}, length={}, depth={}, offsetForward={}, offsetSide={}, offsetVertical={})",
                    companion.getUUID(), site.getBlockPos(), site.quarryWidth(), site.quarryLength(), site.quarryDepth(),
                    site.offsetForward(), site.offsetSide(), site.offsetVertical()
            );
            BlockPos firstMiningPosition = TunnelGeometry.origin(site);
            if (!isReachableByPath(companion, firstMiningPosition)) {
                Dropzone.LOGGER.warn(
                        "[dropzone-quarry] {} claimed site at {} but its first mining position {} looks unreachable "
                                + "from here - the approach may need an easier path or the site may need relocating",
                        companion.getUUID(), site.getBlockPos(), firstMiningPosition
                );
            }
        } else {
            site.renewClaim(companion);
        }

        QuarryDigState quarry = state.quarryDigState();
        if (quarry == null) {
            quarry = new QuarryDigState();
            state.setQuarryDigState(quarry);
        }
        if (quarry.phase() == QuarryDigState.Phase.BUILDING) {
            return findQuarryStaircaseTarget(companion, level, site, state, quarry);
        }
        return findQuarryLayerDigTarget(companion, level, site, state, quarry);
    }

    private static Optional<BlockPos> findQuarryLayerDigTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, CompanionMiningState state, QuarryDigState quarry
    ) {
        if (quarry.trip() != QuarryDigState.Trip.NONE) {
            return Optional.empty();
        }
        if (AssignedStorage.isCargoFull(companion) && AssignedStorage.resolveChest(companion).isPresent()
                && !isDepositOnCooldown(level, quarry.lastDepositAttemptTick())) {
            Dropzone.LOGGER.info(
                    "[dropzone-quarry] {} cargo is full at site {}, heading to its home chest before continuing",
                    companion.getUUID(), site.getBlockPos()
            );
            quarry.setTrip(QuarryDigState.Trip.DEPOSITING);
            return Optional.empty();
        }

        TunnelGeometry.ScanResult scan = QuarryGeometry.findNextUnclearedLayerPosition(
                site, quarry.layerIndex(), level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        );
        boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            Dropzone.LOGGER.info(
                    "[dropzone-quarry] {} layer {} scan at site {} -> {} {}",
                    companion.getUUID(), quarry.layerIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
            );
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            quarry.setPhase(QuarryDigState.Phase.BUILDING);
            return findQuarryStaircaseTarget(companion, level, site, state, quarry);
        }
        return scan.position();
    }

    private static Optional<BlockPos> findQuarryStaircaseTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, CompanionMiningState state, QuarryDigState quarry
    ) {
        if (quarry.trip() != QuarryDigState.Trip.NONE) {
            return Optional.empty();
        }
        if (quarry.material() == null) {
            Optional<Block> selected = StaircaseMaterials.selectMaterial(companion);
            if (selected.isEmpty()) {
                if (isWithdrawOnCooldown(level, quarry.lastWithdrawAttemptTick())) {
                    return Optional.empty();
                }
                Dropzone.LOGGER.info(
                        "[dropzone-quarry] {} has no staircase-building material at site {}, heading to its home chest",
                        companion.getUUID(), site.getBlockPos()
                );
                quarry.setTrip(QuarryDigState.Trip.WITHDRAWING);
                return Optional.empty();
            }
            quarry.setMaterial(selected.get());
            Dropzone.LOGGER.info("[dropzone-quarry] {} selected {} to build the staircase at site {}", companion.getUUID(), selected.get(), site.getBlockPos());
        }

        QuarryGeometry.StaircaseScanResult scan = QuarryGeometry.findNextIncompleteStaircaseCellForLayer(
                site, quarry.layerIndex(), level, quarry.material(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        );
        boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            Dropzone.LOGGER.info(
                    "[dropzone-quarry] {} layer {} staircase scan at site {} -> {} {}",
                    companion.getUUID(), quarry.layerIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
            );
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            if (quarry.layerIndex() >= site.quarryDepth() - 1) {
                site.markComplete();
                site.release(companion);
                state.clearActiveSite();
                return Optional.empty();
            }
            quarry.setLayerIndex(quarry.layerIndex() + 1);
            quarry.setPhase(QuarryDigState.Phase.DIGGING);
            return findQuarryLayerDigTarget(companion, level, site, state, quarry);
        }
        if (scan.outcome() != TunnelGeometry.ScanOutcome.FOUND) {
            return Optional.empty();
        }
        if (level.getBlockState(scan.pos()).isAir() && !hasMaterial(companion, quarry.material())) {
            if (isWithdrawOnCooldown(level, quarry.lastWithdrawAttemptTick())) {
                return Optional.empty();
            }
            quarry.setTrip(QuarryDigState.Trip.WITHDRAWING);
            return Optional.empty();
        }
        state.setBuildTarget(scan.pos(), scan.expectedState());
        return Optional.of(scan.pos());
    }

    /**
     * {@link BranchBuildState#lastWithdrawAttemptTick()} defaults to {@code Long.MIN_VALUE} to mean
     * "never attempted" - subtracting that from a real, positive {@code getGameTime()} overflows
     * (wraps around to another huge negative number), which made the very first withdraw attempt on
     * any build look like it was already on cooldown and silently do nothing, forever. Comparing
     * against the sentinel explicitly avoids the overflow entirely.
     */
    private static boolean isWithdrawOnCooldown(ServerLevel level, long lastWithdrawAttemptTick) {
        return lastWithdrawAttemptTick != Long.MIN_VALUE
                && level.getGameTime() - lastWithdrawAttemptTick < StaircaseSupplyController.WITHDRAW_RETRY_COOLDOWN_TICKS;
    }

    private static boolean isDepositOnCooldown(ServerLevel level, long lastDepositAttemptTick) {
        return lastDepositAttemptTick != Long.MIN_VALUE
                && level.getGameTime() - lastDepositAttemptTick < StaircaseSupplyController.WITHDRAW_RETRY_COOLDOWN_TICKS;
    }

    private static boolean hasMaterial(CompanionEntity companion, Block material) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (!stack.isEmpty() && stack.is(material.asItem())) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveSite(CompanionEntity companion, ServerLevel level, WorkSiteJobType expectedTask) {
        CompanionMiningState state = companion.getMiningState();
        String prefix = "[dropzone-" + expectedTask.name().toLowerCase() + "]";
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            Dropzone.LOGGER.info("{} {} lost site at {}: no WorkSiteMarkerBlockEntity there anymore", prefix, companion.getUUID(), sitePos);
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.MINING || site.miningTask() != expectedTask) {
            Dropzone.LOGGER.info(
                    "{} {} lost site at {}: category/task changed to {}/{}",
                    prefix, companion.getUUID(), sitePos, site.category(), site.miningTask()
            );
            site.release(companion);
            state.clearActiveSite();
            return null;
        }
        if (!site.isClaimedBy(companion)) {
            Dropzone.LOGGER.info(
                    "{} {} lost site at {}: no longer claimed by this companion (claimedBy={}, claimedByName={})",
                    prefix, companion.getUUID(), sitePos, site.claimedBy(), site.claimedByName()
            );
            state.clearActiveSite();
            return null;
        }
        return site;
    }

    private static Optional<BlockPos> findScoutTarget(CompanionEntity companion) {
        Level level = companion.level();
        BlockPos origin = companion.blockPosition();
        CompanionMiningState state = companion.getMiningState();
        int radius = searchRadiusBlocks(companion);
        Optional<BlockPos> home = companion.getHomePos();
        boolean boundToHome = home.isPresent() && companion.getHomeDimension() != null
                && level.dimension().equals(companion.getHomeDimension());
        double workRadiusSqr = (double) companion.getWorkRadius() * companion.getWorkRadius();
        long deadline = System.nanoTime() + MAX_SCAN_NANOS;

        int visited = 0;
        int reachabilityChecks = 0;
        for (int r = 0; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = -SEARCH_HEIGHT_SPAN; dy <= SEARCH_HEIGHT_SPAN; dy++) {
                        visited++;
                        if (visited >= MAX_BLOCKS_PER_SCAN) {
                            return Optional.empty();
                        }
                        if (visited % DEADLINE_CHECK_INTERVAL == 0 && System.nanoTime() >= deadline) {
                            return Optional.empty();
                        }
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (!level.isAreaLoaded(pos, 0)) {
                            continue;
                        }
                        if (boundToHome && home.get().distSqr(pos) > workRadiusSqr) {
                            continue;
                        }
                        if (state.failedTargets().isRecentlyFailed(pos)) {
                            continue;
                        }
                        if (!isStillValidScoutTarget(companion, pos)) {
                            continue;
                        }
                        if (System.nanoTime() >= deadline) {
                            return Optional.empty();
                        }
                        BlockPos immutable = pos.immutable();
                        if (isReachable(companion, immutable)) {
                            return Optional.of(immutable);
                        }
                        state.failedTargets().recordFailure(immutable);
                        if (++reachabilityChecks >= MAX_REACHABILITY_CHECKS) {
                            return Optional.empty();
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isReachable(CompanionEntity companion, BlockPos pos) {
        if (companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= MINE_RANGE_SQR) {
            return true;
        }
        return isReachableByPath(companion, pos);
    }

    private static boolean isReachableByPath(CompanionEntity companion, BlockPos pos) {
        Path path = companion.getNavigation().createPath(pos, 0);
        return path != null && path.canReach();
    }

    private static boolean isStillValidTarget(CompanionEntity companion, BlockPos pos) {
        CompanionMiningState state = companion.getMiningState();
        WorkSiteJobType task = state.activeSiteTask();
        BranchBuildState build = state.branchBuildState();
        if (task == WorkSiteJobType.BRANCH && build != null && build.phase() == BranchBuildState.Phase.BUILDING) {
            // A target is still valid as long as the world doesn't already match what it's supposed
            // to become - buildExpectedState() covers both cases a staircase cell can be in (may
            // still need digging, or already need placing).
            return isStillValidBranchBuildTarget(companion, pos);
        }
        if (task == WorkSiteJobType.TUNNEL) {
            return isStillValidTunnelTarget(companion, pos);
        }
        if (task == WorkSiteJobType.BRANCH) {
            return isStillValidBranchTarget(companion, pos);
        }
        QuarryDigState quarry = state.quarryDigState();
        if (task == WorkSiteJobType.QUARRY && quarry != null && quarry.phase() == QuarryDigState.Phase.BUILDING) {
            return isStillValidQuarryBuildTarget(companion, pos);
        }
        if (task == WorkSiteJobType.QUARRY) {
            return isStillValidQuarryTarget(companion, pos);
        }
        return isStillValidScoutTarget(companion, pos);
    }

    /**
     * Unlike a dig target (valid as long as it's still solid, unbroken rock inside the site), a
     * staircase target is valid as long as the world simply doesn't already match what it's
     * supposed to become - it might currently be native solid rock (still needs digging) or already
     * air (needs placing), and both are legitimate states for a not-yet-finished cell.
     */
    private static boolean isStillValidBranchBuildTarget(CompanionEntity companion, BlockPos pos) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        CompanionMiningState state = companion.getMiningState();
        BlockState expected = state.buildExpectedState();
        if (expected == null || resolveActiveSite(companion, serverLevel, WorkSiteJobType.BRANCH) == null || !serverLevel.isAreaLoaded(pos, 0)) {
            return false;
        }
        return !serverLevel.getBlockState(pos).equals(expected);
    }

    private static boolean isStillValidTunnelTarget(CompanionEntity companion, BlockPos pos) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, serverLevel, WorkSiteJobType.TUNNEL);
        if (site == null || !serverLevel.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = serverLevel.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getDestroySpeed(serverLevel, pos) < 0) {
            return false;
        }
        return TunnelGeometry.contains(site, pos);
    }

    private static boolean isStillValidBranchTarget(CompanionEntity companion, BlockPos pos) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, serverLevel, WorkSiteJobType.BRANCH);
        if (site == null || !serverLevel.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = serverLevel.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getDestroySpeed(serverLevel, pos) < 0) {
            return false;
        }
        return BranchGeometry.contains(site, pos);
    }

    private static boolean isStillValidQuarryTarget(CompanionEntity companion, BlockPos pos) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, serverLevel, WorkSiteJobType.QUARRY);
        if (site == null || !serverLevel.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = serverLevel.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getDestroySpeed(serverLevel, pos) < 0) {
            return false;
        }
        return QuarryGeometry.contains(site, pos);
    }

    private static boolean isStillValidQuarryBuildTarget(CompanionEntity companion, BlockPos pos) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        CompanionMiningState state = companion.getMiningState();
        BlockState expected = state.buildExpectedState();
        if (expected == null || resolveActiveSite(companion, serverLevel, WorkSiteJobType.QUARRY) == null || !serverLevel.isAreaLoaded(pos, 0)) {
            return false;
        }
        return !serverLevel.getBlockState(pos).equals(expected);
    }

    private static boolean isStillValidScoutTarget(CompanionEntity companion, BlockPos pos) {
        Level level = companion.level();
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        boolean minable = isMinable(companion, state);
        boolean exposed = isExposed(level, pos);
        boolean safe = isSafeToMine(level, pos);
        return minable && exposed && safe;
    }

    static boolean isMinable(CompanionEntity companion, BlockState state) {
        if (state.isAir()) {
            return false;
        }
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) {
            return false;
        }
        boolean tagged = item.builtInRegistryHolder().is(ORES_TAG);
        if (!tagged) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (companion.getWorkJobBlacklist(WorkJob.MINING).contains(id)) {
            return false;
        }
        Set<ResourceLocation> whitelist = companion.getWorkJobWhitelist(WorkJob.MINING);
        return whitelist.isEmpty() || whitelist.contains(id);
    }

    static boolean isExposed(Level level, BlockPos pos) {
        for (Direction face : FACES) {
            if (isOpenFace(level.getBlockState(pos.relative(face)))) {
                return true;
            }
        }
        return false;
    }

    static boolean isSafeToMine(Level level, BlockPos pos) {
        for (Direction face : FACES) {
            BlockState neighbor = level.getBlockState(pos.relative(face));
            if (isOpenFace(neighbor) && neighbor.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOpenFace(BlockState state) {
        return state.isAir() || !state.getFluidState().isEmpty() || !state.canOcclude();
    }

    private static boolean tryMineBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        CompanionMiningState state = companion.getMiningState();
        WorkSiteJobType task = state.activeSiteTask();
        BranchBuildState build = state.branchBuildState();
        if (task == WorkSiteJobType.BRANCH && build != null && build.phase() == BranchBuildState.Phase.BUILDING) {
            if (!level.getBlockState(pos).isAir()) {
                return tryMineTunnelBlock(companion, level, pos);
            }
            return tryPlaceStaircaseBlock(companion, level, pos, state.buildExpectedState(), build.material());
        }
        QuarryDigState quarry = state.quarryDigState();
        if (task == WorkSiteJobType.QUARRY && quarry != null && quarry.phase() == QuarryDigState.Phase.BUILDING) {
            if (!level.getBlockState(pos).isAir()) {
                return tryMineTunnelBlock(companion, level, pos);
            }
            return tryPlaceStaircaseBlock(companion, level, pos, state.buildExpectedState(), quarry.material());
        }
        if (task == WorkSiteJobType.TUNNEL || task == WorkSiteJobType.BRANCH || task == WorkSiteJobType.QUARRY) {
            return tryMineTunnelBlock(companion, level, pos);
        }
        return tryMineScoutBlock(companion, level, pos);
    }

    /**
     * The placement half of a staircase cell's dig-then-place cycle - only ever called once
     * {@link #tryMineBlock} sees the target has already been cleared to air. Always consumes one
     * unit of the plain material {@link net.minecraft.world.item.BlockItem} from cargo, regardless
     * of whether {@code expected} is a plain block or a stairs blockstate of that same material -
     * there is no crafting subsystem anywhere in this mod to produce a separate stairs item, so the
     * stairs shape is a placement-time cosmetic upgrade only, not a separately tracked resource.
     */
    private static boolean tryPlaceStaircaseBlock(CompanionEntity companion, ServerLevel level, BlockPos pos, @Nullable BlockState expected, @Nullable Block material) {
        if (expected == null || material == null) {
            return false;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty() || !stack.is(material.asItem())) {
                continue;
            }
            stack.shrink(1);
            level.setBlockAndUpdate(pos, expected);
            return true;
        }
        return false;
    }

    /**
     * Unlike Scout, a Work Site dig (Tunnel or Branch) has to physically clear whatever is in its
     * path rather than only ever selecting ore it is guaranteed to have the right tool for - so
     * this always breaks through (matching what the preview promised) even if the equipped tool
     * yields no drops for the block, rather than leaving a permanent gap the dig can never get
     * past. Shared verbatim by both job types - nothing in its body is Tunnel-specific.
     */
    private static boolean tryMineTunnelBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return true;
        }
        if (state.getDestroySpeed(level, pos) < 0) {
            return false;
        }
        ensureToolEquippedFor(companion, state);
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<ItemStack> drops = tool.isCorrectToolForDrops(state)
                ? Block.getDrops(state, level, pos, blockEntity, companion, tool)
                : List.of();
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, pos, remainder);
            }
        }
        if (tool.isDamageableItem()) {
            tool.hurtAndBreak(1, companion, EquipmentSlot.MAINHAND);
        }
        return true;
    }

    /**
     * A hard cap on total cells visited, purely as a performance backstop - see {@link
     * #STUCK_RECOVERY_MAX_OPEN_DISTANCE} for the bound that actually keeps the search local.
     */
    private static final int STUCK_RECOVERY_MAX_OPEN_CELLS = 400;

    /**
     * How far (real distance from the companion, not open-space steps) stuck-recovery digging is
     * willing to search before giving up for this tick. This is what actually keeps the search local
     * regardless of how much of the site is already dug out - see {@link #tryDigTowardStuckTarget}'s
     * own doc comment for why a cell-count cap alone wasn't enough. Generous on purpose: the whole
     * point of searching through open space instead of a raw radius is to reach a fallback stepping-
     * stone that can land a few cells deep into an adjacent structure, so the bound needs enough
     * reach to actually get there, not just to the nearest wall in a straight line.
     */
    private static final double STUCK_RECOVERY_MAX_OPEN_DISTANCE = 10.0;
    private static final double STUCK_RECOVERY_MAX_OPEN_DISTANCE_SQR = STUCK_RECOVERY_MAX_OPEN_DISTANCE * STUCK_RECOVERY_MAX_OPEN_DISTANCE;

    /**
     * Last-resort recovery for when there is no walkable route to the current approach waypoint at
     * all - confirmed via {@link Path#canReach()}, not merely "far" or "slow" - rather than
     * repeatedly reissuing a doomed {@code moveTo} and waiting out the full
     * {@link #APPROACH_TIMEOUT_TICKS} every time. A live report traced exactly this: the companion
     * mines the nearest-uncleared cell in a row first, which can leave non-contiguous gaps behind it,
     * so it can end up standing in a pocket with a verified-open waypoint nearby that it nonetheless
     * has no walkable path to. Three such timeouts on the same staircase cell permanently exclude it
     * from ever being retried ({@link FailedTargetTracker}), which was quietly reported as "the
     * segment is complete" and skipped straight to the next floor - the staircase itself ends up with
     * a real, permanent hole. A companion is a miner before it is a walker, so when walking finds
     * nothing, this mines through a solid block instead of waiting - a genuine, if inelegant, way out
     * of any pocket that digging (not walking) created in the first place, matching a live report's
     * own expectation ("the bot doesn't really try to readjust its position to try and get closer in
     * order to mine what it needs").
     * <p>
     * An early version picked "whichever diggable block is nearest the target within a fixed radius"
     * - a straight-line distance check, not a connectivity check. A live report caught exactly the
     * failure this invites: recovery kept digging *something* every tick, yet the approach still
     * timed out, over and over, because the block it picked could be geometrically close to the
     * target while not actually being reachable from wherever the companion was really standing (the
     * same "nearest-to-target, not nearest-to-me" mistake round five of this bug family already made
     * once, in a different method). This searches outward from the companion's own position instead,
     * through cells it can actually already reach, and only ever picks a solid block directly
     * touching that real reachable space - guaranteed connected by construction, not by hoping the
     * radius happened to land somewhere useful.
     * <p>
     * The open-space search is bounded by real distance from the companion ({@link
     * #STUCK_RECOVERY_MAX_OPEN_DISTANCE}), not merely by a total cell count - a live report on a
     * partway-progressed site found the cell-count cap alone wasn't enough: once several floors'
     * worth of shaft, branches, and staircase are already open and all connected, that whole network
     * can approach the cap on its own, exhausting the search on already-explored open rooms before it
     * ever reaches the one nearby wall that actually needed breaking through. Capping by distance
     * keeps the search genuinely local regardless of how much of the site is already dug out.
     */
    private static boolean tryDigTowardStuckTarget(CompanionEntity companion, ServerLevel level, BlockPos target) {
        CompanionMiningState state = companion.getMiningState();
        WorkSiteJobType task = state.activeSiteTask();
        if (task != WorkSiteJobType.TUNNEL && task != WorkSiteJobType.BRANCH && task != WorkSiteJobType.QUARRY) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, task);
        if (site == null) {
            return false;
        }
        BlockPos feet = companion.blockPosition();
        Set<BlockPos> visitedOpen = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        visitedOpen.add(feet);
        visitedOpen.add(feet.above());
        frontier.add(feet);
        frontier.add(feet.above());

        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        while (!frontier.isEmpty() && visitedOpen.size() <= STUCK_RECOVERY_MAX_OPEN_CELLS) {
            BlockPos current = frontier.poll();
            for (Direction face : Direction.values()) {
                BlockPos neighbor = current.relative(face);
                if (visitedOpen.contains(neighbor) || !level.isAreaLoaded(neighbor, 0)) {
                    continue;
                }
                if (neighbor.distSqr(feet) > STUCK_RECOVERY_MAX_OPEN_DISTANCE_SQR) {
                    // Too far from the companion's own real position to count as "nearby" - the
                    // whole reason this is a distance bound and not just a cell-count cap (see the
                    // constant's own doc comment): an already-open network from earlier floors can
                    // otherwise consume the entire cell budget without ever getting this far out.
                    continue;
                }
                BlockState neighborState = level.getBlockState(neighbor);
                boolean open = neighborState.isAir() || !neighborState.getFluidState().isEmpty();
                if (open) {
                    // Real, already-open space the companion could in principle walk through -
                    // expand the search frontier into it, so cells several steps away (through a
                    // corridor, not just in a straight line) are still reachable by this search.
                    visitedOpen.add(neighbor);
                    frontier.add(neighbor);
                    continue;
                }
                if (!isDiggableForStuckRecovery(task, site, level, neighbor, state)) {
                    continue;
                }
                double distSqr = neighbor.distSqr(target);
                if (best == null || distSqr < bestDistSqr) {
                    best = neighbor;
                    bestDistSqr = distSqr;
                }
            }
        }
        if (best == null) {
            return false;
        }
        Dropzone.LOGGER.info(
                "{} {} no walkable route to {}, digging {} instead (reached via open space)", logPrefix(state), companion.getUUID(), target, best
        );
        boolean dug = tryMineTunnelBlock(companion, level, best);
        if (dug) {
            state.markStuckRecoveryDug();
        }
        return dug;
    }

    private static boolean isDiggableForStuckRecovery(
            WorkSiteJobType task, WorkSiteMarkerBlockEntity site, ServerLevel level, BlockPos pos, CompanionMiningState state
    ) {
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState blockState = level.getBlockState(pos);
        if (blockState.isAir() || !blockState.getFluidState().isEmpty()) {
            return false;
        }
        if (blockState.getDestroySpeed(level, pos) < 0) {
            return false;
        }
        if (state.failedTargets().isPermanentlyFailed(pos)) {
            return false;
        }
        if (task == WorkSiteJobType.TUNNEL) {
            return TunnelGeometry.contains(site, pos);
        }
        if (task == WorkSiteJobType.QUARRY) {
            return QuarryGeometry.contains(site, pos);
        }
        // Shaft/branch bounds, never an already-built staircase segment, even the pillar-excluded
        // cells of it. A live report confirmed the obvious problem with allowing the latter: the
        // staircase is a strictly ordered, physically load-bearing structure (top-down build order,
        // the companion has to walk back down through what it already built), while a shaft/branch
        // dig target has neither property - any in-bounds block there is always fair game regardless
        // of order. Digging an adjacent staircase cell "to get unstuck" could just as easily be an
        // already-finished tread from a floor above, breaking the very structure the companion needs
        // to stand on.
        //
        // Scoped to the currently active floor only, never the whole site - a second live report
        // caught the reason why: by the time a floor's own staircase segment is building, that
        // floor's own shaft/branches are already fully dug (all air), so the whole-site contains()
        // check's only remaining solid matches belong to some *other* floor - almost always the next
        // one down, sitting directly beneath. Stuck on the staircase's last couple of cells, recovery
        // was reaching straight past them into the next floor's own shaft instead, only "finishing"
        // the staircase once that entire next floor's dig was done - silently violating the same
        // dig-then-stairs-then-next-floor order this whole file exists to enforce.
        BranchBuildState build = state.branchBuildState();
        if (build == null) {
            return BranchGeometry.contains(site, pos);
        }
        if (BranchGeometry.containsForFloor(site, build.floorIndex(), pos)) {
            return true;
        }
        if (!BranchGeometry.isWithinStaircaseSegment(site, build.floorIndex(), pos)) {
            return false;
        }
        // The one deliberate exception: this floor's own staircase segment. While it's still in its
        // dig phase it's guaranteed completely untouched native rock - building never starts before
        // digging finishes - so unlike an earlier floor's segment, there is nothing there yet to
        // protect, and any cell in it is fair game. Once it's building, a cell is fair game only if
        // it does NOT already hold its own correct final state - that excludes an already-placed
        // pillar or tread (never destroy real progress) while still allowing untouched rock or a
        // wrong-material remnant from a mid-build material switch, exactly the cells a companion
        // stuck while navigating its own half-built spiral actually needs to clear.
        if (build.phase() == BranchBuildState.Phase.DIGGING) {
            return true;
        }
        Block material = build.material();
        return material != null && !BranchGeometry.staircaseCellAlreadyMatchesExpected(site, level, pos, material);
    }

    private static boolean tryMineScoutBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isMinable(companion, state)) {
            return false;
        }
        ensurePickaxeEquipped(companion);
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!tool.isCorrectToolForDrops(state)) {
            return false;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, companion, tool);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, pos, remainder);
            }
        }
        if (tool.isDamageableItem()) {
            tool.hurtAndBreak(1, companion, EquipmentSlot.MAINHAND);
        }
        return true;
    }

    private static void ensurePickaxeEquipped(CompanionEntity companion) {
        ItemStack mainhand = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (mainhand.getItem() instanceof PickaxeItem) {
            return;
        }
        companion.trySwapToWeaponOfCategory(stack -> stack.getItem() instanceof PickaxeItem);
    }

    /**
     * Unlike Scout (which only ever targets ore, always pickaxe-category), a Tunnel has to clear
     * whatever terrain it happens to pass through - so it matches its equipped tool to the actual
     * block instead of always forcing a pickaxe, the same way a player would swap tools by hand.
     * Anything not shovel/axe/hoe-preferred (stone, ore, and everything else) still falls back to
     * a pickaxe, matching the previous unconditional behavior.
     */
    private static void ensureToolEquippedFor(CompanionEntity companion, BlockState state) {
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            trySwapToToolType(companion, ShovelItem.class);
        } else if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
            trySwapToToolType(companion, AxeItem.class);
        } else if (state.is(BlockTags.MINEABLE_WITH_HOE)) {
            trySwapToToolType(companion, HoeItem.class);
        } else {
            ensurePickaxeEquipped(companion);
        }
    }

    private static void trySwapToToolType(CompanionEntity companion, Class<? extends Item> toolClass) {
        ItemStack mainhand = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (toolClass.isInstance(mainhand.getItem())) {
            return;
        }
        companion.trySwapToWeaponOfCategory(stack -> toolClass.isInstance(stack.getItem()));
    }
}
