package com.dorosz.dropzone.ai.mining;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.homebase.ToolSupply;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;
import com.dorosz.dropzone.profiling.AiProfiler;
import com.dorosz.dropzone.worksite.BranchGeometry;
import com.dorosz.dropzone.worksite.QuarryGeometry;
import com.dorosz.dropzone.worksite.StaircaseMaterials;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CompanionMiningController {
    private CompanionMiningController() {}

    public static final int[] SEARCH_RADIUS_STEPS = {16, 32, 48, 64};
    public static final int BLOCKED_SITE_SCAN_RETRY_TICKS = 40;

    private static final Direction[] FACES = Direction.values();
    private static final int SEARCH_HEIGHT_SPAN = 8;
    private static final int MAX_BLOCKS_PER_SCAN = 400_000;
    private static final long MAX_SCAN_NANOS = 3_000_000L;
    private static final int DEADLINE_CHECK_INTERVAL = 512;
    private static final double SPEED_MODIFIER = 1.0D;
    static final double MINE_RANGE = 5.0D;
    static final double MINE_RANGE_SQR = MINE_RANGE * MINE_RANGE;
    private static final int REACH_RINGS = (int) Math.ceil(MINE_RANGE);
    private static final int MIN_POSITIONS_BEFORE_DEADLINE = (2 * REACH_RINGS + 1) * (2 * REACH_RINGS + 1) * (2 * SEARCH_HEIGHT_SPAN + 1);
    private static final float SCOUT_PROBE_RANGE = 72.0F;
    private static final int SCOUT_PROBE_NODES = 1024;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    private static final int STEP_ASIDE_RETRY_TICKS = 10;
    private static final double SUPPORT_PROBE_DEPTH = 1.0E-3D;
    private static final int TICKS_PER_APPROACH_BLOCK = 5;
    private static final int STUCK_WARNING_TICKS = 40;
    private static final int SWING_INTERVAL_TICKS = 6;
    private static final int HIT_SOUND_INTERVAL_TICKS = 4;
    private static final long MISSING_TOOL_NOTICE_TICKS = 1200L;
    private static final int MAX_REACHABILITY_CHECKS = 5;
    private static final int DEBUG_PACKET_INTERVAL_TICKS = 5;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final String SITE_SCAN_BUCKET = AiProfiler.SCAN_PREFIX + "miningSiteScan";
    private static final String SCOUT_SCAN_BUCKET = AiProfiler.SCAN_PREFIX + "miningScoutScan";

    public static boolean isActive(CompanionEntity companion) {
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
            if (!found.get().equals(state.targetPos())) {
                state.setTarget(found.get());
                BlockState oreState = serverLevel.getBlockState(found.get());
                companion.recordOreDiscovered(oreState);
                companion.tryBark("event.ore_found", oreState.getBlock().getName().getString());
            }
            return true;
        }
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
            if (StaircaseSupplyController.tick(companion, ticks, build.material(), build::setMaterial, build.chestVisit())) {
                build.setWithdrawing(false);
                build.setLastWithdrawAttemptTick(serverLevel.getGameTime());
                companion.markWorkCheckpoint();
            }
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }
        QuarryDigState quarry = state.quarryDigState();
        if (quarry != null && quarry.trip() != QuarryDigState.Trip.NONE) {
            QuarryDigState.Trip trip = quarry.trip();
            int ticks = quarry.incrementTripTicks();
            boolean tripOver = trip == QuarryDigState.Trip.WITHDRAWING
                    ? StaircaseSupplyController.tick(companion, ticks, quarry.material(), quarry::setMaterial, quarry.chestVisit())
                    : CompanionBreakController.tickDepositTrip(companion, ticks, quarry.chestVisit());
            if (tripOver) {
                if (trip == QuarryDigState.Trip.WITHDRAWING) {
                    quarry.setLastWithdrawAttemptTick(serverLevel.getGameTime());
                } else {
                    quarry.setLastDepositAttemptTick(serverLevel.getGameTime());
                }
                quarry.setTrip(QuarryDigState.Trip.NONE);
                companion.markWorkCheckpoint();
            }
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }
        clearStaleBreakOverlay(companion, serverLevel, state);
        if (isSiteDigTask(state.activeSiteTask()) && !companion.hasToolType(PickaxeItem.class)) {
            tickPickaxeFetch(companion, serverLevel, state);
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
            if (ticks == 1) {
                state.setApproachTimeoutTicks(approachTimeoutTicksFor(Math.sqrt(distanceSqr)));
            }
            if (ChestTripController.readyToRepath(companion, ticks)) {
                BlockPos navTarget = approachDestination(companion, serverLevel, target);
                boolean alreadyThere = navTarget.equals(companion.blockPosition());
                Path path = alreadyThere ? null : approachPath(companion, state, navTarget);
                boolean reachable = !alreadyThere && isApproachPathUsable(companion, state, path, target);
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
                        companion.getNavigation().moveTo(path, SPEED_MODIFIER);
                    }
                }
            }
            companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
            publishMiningDebug(companion, serverLevel, target, ticks >= STUCK_WARNING_TICKS);
            if (ticks >= state.approachTimeoutTicks()) {
                if (state.activeSitePos() != null) {
                    Dropzone.LOGGER.info("{} {} approach to {} timed out after {} ticks, marking failed", logPrefix(state), companion.getUUID(), target, ticks);
                }
                boolean genuinelyStuck = state.everUnreachableThisApproach() && !state.stuckRecoveryDugThisApproach();
                state.failedTargets().recordFailure(target);
                state.clearTarget();
                companion.markWorkCheckpoint();
                tryRecoverFromBeingLost(companion, state, genuinelyStuck);
            }
            return;
        }

        publishMiningDebug(companion, serverLevel, target, false);
        if (state.activeSitePos() == null) {
            companion.getNavigation().stop();
        }
        if (state.activeSiteTask() == WorkSiteJobType.BRANCH && wouldPlaceABlockOnItself(companion, serverLevel, target)) {
            stepOutOfTheCellToFill(companion, serverLevel, state, target);
            return;
        }
        SiteBreak siteBreak = advanceSiteBreak(companion, serverLevel, state, target);
        if (siteBreak == SiteBreak.WORKING) {
            return;
        }
        if (siteBreak == SiteBreak.TOO_WEAK) {
            state.failedTargets().recordFailure(target);
            state.clearTarget();
            companion.markWorkCheckpoint();
            return;
        }
        boolean mined = tryMineBlock(companion, serverLevel, target);
        state.clearTarget();
        companion.markWorkCheckpoint();
        if (!mined) {
            if (state.activeSitePos() != null) {
                Dropzone.LOGGER.info("{} {} failed to mine {} (tryMineTunnelBlock returned false)", logPrefix(state), companion.getUUID(), target);
            }
            state.failedTargets().recordFailure(target);
            return;
        }
        Optional<BlockPos> next = findTarget(companion, serverLevel);
        if (next.isPresent() && !next.get().equals(state.targetPos())) {
            state.setTarget(next.get());
            BlockState oreState = serverLevel.getBlockState(next.get());
            companion.recordOreDiscovered(oreState);
            companion.tryBark("event.ore_found", oreState.getBlock().getName().getString());
        }
    }

    private static boolean wouldPlaceABlockOnItself(CompanionEntity companion, ServerLevel level, BlockPos target) {
        return level.getBlockState(target).isAir() && companion.getBoundingBox().intersects(new AABB(target));
    }

    private static void stepOutOfTheCellToFill(CompanionEntity companion, ServerLevel level, CompanionMiningState state, BlockPos target) {
        int ticks = state.incrementApproachTicks();
        if (ticks >= APPROACH_TIMEOUT_TICKS) {
            Dropzone.LOGGER.info("{} {} could not step out of {} to fill it, marking failed", logPrefix(state), companion.getUUID(), target);
            state.failedTargets().recordFailure(target);
            state.clearTarget();
            companion.markWorkCheckpoint();
            return;
        }
        if ((ticks - 1) % STEP_ASIDE_RETRY_TICKS != 0) {
            return;
        }
        BlockPos feet = companion.blockPosition();
        BlockPos spot = isClearOfTheCellToFill(feet, target) ? feet : null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos beside = feet.relative(direction);
            if (spot == null && isClearOfTheCellToFill(beside, target) && canStandIn(level, beside)) {
                spot = beside;
            }
        }
        if (spot == null) {
            return;
        }
        companion.getNavigation().stop();
        companion.getMoveControl().setWantedPosition(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, SPEED_MODIFIER);
    }

    private static boolean isClearOfTheCellToFill(BlockPos standing, BlockPos target) {
        return !standing.equals(target) && !standing.above().equals(target);
    }

    private static boolean canStandIn(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && !level.getBlockState(pos.below()).isAir();
    }

    private static String logPrefix(CompanionMiningState state) {
        WorkSiteJobType task = state.activeSiteTask();
        return task == null ? "[dropzone-worksite]" : "[dropzone-" + task.name().toLowerCase() + "]";
    }

    @Nullable
    private static Path approachPath(CompanionEntity companion, CompanionMiningState state, BlockPos navTarget) {
        if (state.activeSiteTask() == null && companion.canProbePathNow()) {
            Path scoutPath = companion.probePath(navTarget, 1, SCOUT_PROBE_RANGE, SCOUT_PROBE_NODES);
            if (isUsableMiningPath(companion, scoutPath, navTarget)) {
                return scoutPath;
            }
        }
        return companion.getNavigation().createPath(navTarget, 1);
    }

    private static int approachTimeoutTicksFor(double distance) {
        return Math.max(APPROACH_TIMEOUT_TICKS, (int) Math.ceil(distance * TICKS_PER_APPROACH_BLOCK));
    }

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

    private static BlockPos approachDestination(CompanionEntity companion, ServerLevel level, BlockPos target) {
        CompanionMiningState state = companion.getMiningState();
        WorkSiteJobType task = state.activeSiteTask();
        BranchBuildState build = state.branchBuildState();
        if (task == WorkSiteJobType.BRANCH && build != null && build.phase() == DigBuildPhase.BUILDING) {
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
        if (task == WorkSiteJobType.QUARRY && quarry != null && quarry.phase() == DigBuildPhase.BUILDING) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.QUARRY);
            return site == null ? target : QuarryGeometry.staircaseApproachWaypoint(site, target);
        }
        if (task == WorkSiteJobType.QUARRY) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.QUARRY);
            return site == null ? target : QuarryGeometry.approachWaypoint(site, level, target);
        }
        return target;
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionMiningState state = companion.getMiningState();
        if (state.activeSitePos() != null) {
            Dropzone.LOGGER.info(
                    "{} {} onLoseControl ({}) while site {} still active (mode={}, breaksEnabled={}, onBreak={})",
                    logPrefix(state), companion.getUUID(), reason, state.activeSitePos(), companion.getMode(), companion.isBreaksEnabled(), companion.isOnBreak()
            );
        }
        abandonChestVisits(companion, state);
        clearBreakOverlay(companion, state);
        state.clearTarget();
        if (reason == ControlLossReason.YIELDED) {
            releaseActiveSite(companion, state);
        }
    }

    private static void releaseActiveSite(CompanionEntity companion, CompanionMiningState state) {
        BlockPos sitePos = state.activeSitePos();
        if (sitePos != null && companion.level().isAreaLoaded(sitePos, 0)
                && companion.level().getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site) {
            site.release(companion);
        }
        state.clearActiveSite();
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
        CompanionMiningState state = companion.getMiningState();
        abandonChestVisits(companion, state);
        clearBreakOverlay(companion, state);
        state.reset();
    }

    private static void abandonChestVisits(CompanionEntity companion, CompanionMiningState state) {
        ChestTripController.abandon(companion, state.toolVisit());
        state.resetToolFetch();
        BranchBuildState build = state.branchBuildState();
        if (build != null) {
            ChestTripController.abandon(companion, build.chestVisit());
        }
        QuarryDigState quarry = state.quarryDigState();
        if (quarry != null) {
            ChestTripController.abandon(companion, quarry.chestVisit());
        }
    }

    public static int searchRadiusBlocks(CompanionEntity companion) {
        int[] sliders = companion.getWorkJobSettings(WorkJob.MINING).sliderIndices();
        int index = sliders.length > 0
                ? Mth.clamp(sliders[0], 0, SEARCH_RADIUS_STEPS.length - 1)
                : SEARCH_RADIUS_STEPS.length / 2;
        return SEARCH_RADIUS_STEPS[index];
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
        if (companion.getMiningState().activeSitePos() != null) {
            return Optional.empty();
        }
        if (!isFreeRoamMiningEnabled(companion) || !ToolSupply.hasOrCanFetch(companion, PickaxeItem.class)) {
            return Optional.empty();
        }
        long started = AiProfiler.start();
        Optional<BlockPos> scoutTarget = findScoutTarget(companion, System::nanoTime);
        AiProfiler.record(SCOUT_SCAN_BUCKET, started);
        return scoutTarget;
    }

    private static boolean isFreeRoamMiningEnabled(CompanionEntity companion) {
        return companion.isWorkToggleOn(WorkJob.MINING, FREE_ROAM_TOGGLE_INDEX);
    }

    private record SiteScanKey(BlockPos site, int settingsVersion, int stage, boolean building, @Nullable Block material) {}

    private static boolean isSiteScanBackedOff(CompanionMiningState state, ServerLevel level, SiteScanKey key) {
        return state.siteScanBackoff().isWaiting(key, level.getGameTime());
    }

    private static void recordSiteScan(
            CompanionMiningState state, ServerLevel level, SiteScanKey key, TunnelGeometry.ScanOutcome outcome, Runnable logLine
    ) {
        boolean blocked = outcome == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || outcome == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!blocked) {
            state.siteScanBackoff().clear();
            logLine.run();
            return;
        }
        boolean startsNewStreak = state.siteScanBackoff().blockUntil(key, level.getGameTime() + BLOCKED_SITE_SCAN_RETRY_TICKS);
        if (startsNewStreak) {
            logLine.run();
        }
    }

    private static <T> T timedSiteScan(Supplier<T> scan) {
        long started = AiProfiler.start();
        T result = scan.get();
        AiProfiler.record(SITE_SCAN_BUCKET, started);
        return result;
    }

    private record SiteClaim(WorkSiteMarkerBlockEntity site, boolean freshlyClaimed) {}

    private static Optional<SiteClaim> resolveOrClaimSite(CompanionEntity companion, ServerLevel level, WorkSiteJobType task, String logPrefix) {
        CompanionMiningState state = companion.getMiningState();
        if (state.activeSiteTask() != null && state.activeSiteTask() != task) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, task);
        if (site != null) {
            site.renewClaim(companion);
            return Optional.of(new SiteClaim(site, false));
        }

        Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                companion, level, WorkJob.MINING, task, companion.getWorkRadius()
        );
        if (found.isEmpty()) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity candidate = found.get();
        if (!ToolSupply.hasOrCanFetch(companion, PickaxeItem.class)) {
            return Optional.empty();
        }
        if (!candidate.tryClaim(companion)) {
            if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                Dropzone.LOGGER.info(
                        "{} {} found site at {} but failed to claim it (already claimed by someone else)",
                        logPrefix, companion.getUUID(), candidate.getBlockPos()
                );
            }
            return Optional.empty();
        }
        state.setActiveSite(candidate.getBlockPos(), task);
        BlockPos firstMiningPosition = TunnelGeometry.origin(candidate);
        if (!isReachableByPath(companion, firstMiningPosition)) {
            Dropzone.LOGGER.warn(
                    "{} {} claimed site at {} but its first mining position {} looks unreachable "
                            + "from here - the approach may need an easier path or the site may need relocating",
                    logPrefix, companion.getUUID(), candidate.getBlockPos(), firstMiningPosition
            );
        }
        return Optional.of(new SiteClaim(candidate, true));
    }

    private static Optional<BlockPos> findTunnelTarget(CompanionEntity companion, ServerLevel level) {
        Optional<SiteClaim> claim = resolveOrClaimSite(companion, level, WorkSiteJobType.TUNNEL, "[dropzone-tunnel]");
        if (claim.isEmpty()) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = claim.get().site();
        if (claim.get().freshlyClaimed()) {
            Dropzone.LOGGER.info(
                    "[dropzone-tunnel] {} claimed site at {} (width={}, height={}, length={}, offsetForward={}, offsetSide={}, offsetVertical={})",
                    companion.getUUID(), site.getBlockPos(), site.width(), site.height(), site.length(),
                    site.offsetForward(), site.offsetSide(), site.offsetVertical()
            );
        }
        CompanionMiningState state = companion.getMiningState();

        SiteScanKey scanKey = new SiteScanKey(site.getBlockPos(), site.settingsVersion(), 0, false, null);
        if (isSiteScanBackedOff(state, level, scanKey)) {
            return Optional.empty();
        }
        TunnelGeometry.ScanResult scan = timedSiteScan(() -> TunnelGeometry.findNextUnclearedPosition(
                site, level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        ));
        recordSiteScan(state, level, scanKey, scan.outcome(), () -> Dropzone.LOGGER.info(
                "[dropzone-tunnel] {} scan at site {} -> {} {}", companion.getUUID(), site.getBlockPos(), scan.outcome(), scan.pos()
        ));
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            site.markComplete();
            site.release(companion);
            state.clearActiveSite();
        }
        return scan.position();
    }

    private static Optional<BlockPos> findBranchTarget(CompanionEntity companion, ServerLevel level) {
        Optional<SiteClaim> claim = resolveOrClaimSite(companion, level, WorkSiteJobType.BRANCH, "[dropzone-branch]");
        if (claim.isEmpty()) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = claim.get().site();
        if (claim.get().freshlyClaimed()) {
            Dropzone.LOGGER.info(
                    "[dropzone-branch] {} claimed site at {} (width={}, height={}, length={}, offsetForward={}, offsetSide={}, offsetVertical={}, floorCount={}, branchesPerFloor={})",
                    companion.getUUID(), site.getBlockPos(), site.width(), site.height(), site.length(),
                    site.offsetForward(), site.offsetSide(), site.offsetVertical(), site.floorCount(), site.branchesPerFloor()
            );
        }
        CompanionMiningState state = companion.getMiningState();

        if (site.floorCount() <= 1) {
            SiteScanKey scanKey = new SiteScanKey(site.getBlockPos(), site.settingsVersion(), 0, false, null);
            if (isSiteScanBackedOff(state, level, scanKey)) {
                return Optional.empty();
            }
            TunnelGeometry.ScanResult scan = timedSiteScan(() -> BranchGeometry.findNextUnclearedPosition(
                    site, level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
            ));
            recordSiteScan(state, level, scanKey, scan.outcome(), () -> Dropzone.LOGGER.info(
                    "[dropzone-branch] {} scan at site {} -> {} {}", companion.getUUID(), site.getBlockPos(), scan.outcome(), scan.pos()
            ));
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
        if (build.settingsVersion() != site.settingsVersion()) {
            build.resetForSettingsChange(site.settingsVersion());
        }
        if (build.phase() == DigBuildPhase.BUILDING) {
            return findStaircaseBuildTarget(companion, level, site, state, build);
        }
        return findFloorDigTarget(companion, level, site, state, build);
    }

    private static Optional<BlockPos> findFloorDigTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, CompanionMiningState state, BranchBuildState build
    ) {
        SiteScanKey scanKey = new SiteScanKey(site.getBlockPos(), site.settingsVersion(), build.floorIndex(), false, null);
        if (isSiteScanBackedOff(state, level, scanKey)) {
            return Optional.empty();
        }
        TunnelGeometry.ScanResult scan = timedSiteScan(() -> BranchGeometry.findNextUnclearedPositionForFloor(
                site, build.floorIndex(), level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        ));
        recordSiteScan(state, level, scanKey, scan.outcome(), () -> Dropzone.LOGGER.info(
                "[dropzone-branch] {} floor {} scan at site {} -> {} {}",
                companion.getUUID(), build.floorIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
        ));
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            if (!BranchGeometry.hasStaircaseFlightBelow(site, build.floorIndex())) {
                site.markComplete();
                site.release(companion);
                state.clearActiveSite();
                return Optional.empty();
            }
            build.setPhase(DigBuildPhase.BUILDING);
            return findStaircaseBuildTarget(companion, level, site, state, build);
        }
        return scan.position();
    }

    private static Optional<BlockPos> findStaircaseBuildTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, CompanionMiningState state, BranchBuildState build
    ) {
        if (build.isWithdrawing()) {
            return Optional.empty();
        }
        if (build.material() == null) {
            Optional<Block> selected = StaircaseMaterials.selectMaterial(companion);
            if (selected.isEmpty()) {
                if (ChestTripController.isOnCooldown(level, build.lastWithdrawAttemptTick())) {
                    return Optional.empty();
                }
                if (!StorageNetwork.beginWithdrawRoute(companion, level, build.chestVisit(), StaircaseMaterials::containsMaterial)) {
                    build.setLastWithdrawAttemptTick(level.getGameTime());
                    return Optional.empty();
                }
                Dropzone.LOGGER.info(
                        "[dropzone-branch] {} has no staircase-building material at site {}, fetching some from storage",
                        companion.getUUID(), site.getBlockPos()
                );
                build.setWithdrawing(true);
                return Optional.empty();
            }
            build.setMaterial(selected.get());
            Dropzone.LOGGER.info("[dropzone-branch] {} selected {} to build the staircase at site {}", companion.getUUID(), selected.get(), site.getBlockPos());
        }

        SiteScanKey scanKey = new SiteScanKey(site.getBlockPos(), site.settingsVersion(), build.floorIndex(), true, build.material());
        if (isSiteScanBackedOff(state, level, scanKey)) {
            return Optional.empty();
        }
        BranchGeometry.StaircaseScanResult scan = timedSiteScan(() -> BranchGeometry.findNextIncompleteStaircaseCellForFloor(
                site, build.floorIndex(), level, companion.blockPosition(), build.material(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        ));
        recordSiteScan(state, level, scanKey, scan.outcome(), () -> Dropzone.LOGGER.info(
                "[dropzone-branch] {} floor {} staircase scan at site {} -> {} {}",
                companion.getUUID(), build.floorIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
        ));
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            if (build.floorIndex() >= site.floorCount() - 1) {
                site.markComplete();
                site.release(companion);
                state.clearActiveSite();
                return Optional.empty();
            }
            build.setFloorIndex(build.floorIndex() + 1);
            build.setPhase(DigBuildPhase.DIGGING);
            return findFloorDigTarget(companion, level, site, state, build);
        }
        if (scan.outcome() != TunnelGeometry.ScanOutcome.FOUND) {
            return Optional.empty();
        }
        if (level.getBlockState(scan.pos()).isAir() && !AssignedStorage.hasInCargo(companion, build.material().asItem())) {
            if (ChestTripController.isOnCooldown(level, build.lastWithdrawAttemptTick())) {
                return Optional.empty();
            }
            build.setWithdrawing(true);
            return Optional.empty();
        }
        state.setBuildTarget(scan.pos(), scan.expectedState());
        return Optional.of(scan.pos());
    }

    private static Optional<BlockPos> findQuarryTarget(CompanionEntity companion, ServerLevel level) {
        Optional<SiteClaim> claim = resolveOrClaimSite(companion, level, WorkSiteJobType.QUARRY, "[dropzone-quarry]");
        if (claim.isEmpty()) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = claim.get().site();
        if (claim.get().freshlyClaimed()) {
            Dropzone.LOGGER.info(
                    "[dropzone-quarry] {} claimed site at {} (width={}, length={}, depth={}, offsetForward={}, offsetSide={}, offsetVertical={})",
                    companion.getUUID(), site.getBlockPos(), site.quarryWidth(), site.quarryLength(), site.quarryDepth(),
                    site.offsetForward(), site.offsetSide(), site.offsetVertical()
            );
        }
        CompanionMiningState state = companion.getMiningState();

        QuarryDigState quarry = state.quarryDigState();
        if (quarry == null) {
            quarry = new QuarryDigState();
            state.setQuarryDigState(quarry);
        }
        if (quarry.settingsVersion() != site.settingsVersion()) {
            quarry.resetForSettingsChange(site.settingsVersion());
        }
        if (quarry.phase() == DigBuildPhase.BUILDING) {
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
        if (AssignedStorage.isCargoFull(companion) && !ChestTripController.isOnCooldown(level, quarry.lastDepositAttemptTick())
                && CompanionBreakController.hasDepositWork(companion)) {
            Dropzone.LOGGER.info(
                    "[dropzone-quarry] {} cargo is full at site {}, heading to storage before continuing",
                    companion.getUUID(), site.getBlockPos()
            );
            quarry.setTrip(QuarryDigState.Trip.DEPOSITING);
            return Optional.empty();
        }

        SiteScanKey scanKey = new SiteScanKey(site.getBlockPos(), site.settingsVersion(), quarry.layerIndex(), false, null);
        if (isSiteScanBackedOff(state, level, scanKey)) {
            return Optional.empty();
        }
        TunnelGeometry.ScanResult scan = timedSiteScan(() -> QuarryGeometry.findNextUnclearedLayerPosition(
                site, quarry.layerIndex(), level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        ));
        recordSiteScan(state, level, scanKey, scan.outcome(), () -> Dropzone.LOGGER.info(
                "[dropzone-quarry] {} layer {} scan at site {} -> {} {}",
                companion.getUUID(), quarry.layerIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
        ));
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            quarry.setPhase(DigBuildPhase.BUILDING);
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
                if (ChestTripController.isOnCooldown(level, quarry.lastWithdrawAttemptTick())) {
                    return Optional.empty();
                }
                if (!StorageNetwork.beginWithdrawRoute(companion, level, quarry.chestVisit(), StaircaseMaterials::containsMaterial)) {
                    quarry.setLastWithdrawAttemptTick(level.getGameTime());
                    return Optional.empty();
                }
                Dropzone.LOGGER.info(
                        "[dropzone-quarry] {} has no staircase-building material at site {}, fetching some from storage",
                        companion.getUUID(), site.getBlockPos()
                );
                quarry.setTrip(QuarryDigState.Trip.WITHDRAWING);
                return Optional.empty();
            }
            quarry.setMaterial(selected.get());
            Dropzone.LOGGER.info("[dropzone-quarry] {} selected {} to build the staircase at site {}", companion.getUUID(), selected.get(), site.getBlockPos());
        }

        SiteScanKey scanKey = new SiteScanKey(site.getBlockPos(), site.settingsVersion(), quarry.layerIndex(), true, quarry.material());
        if (isSiteScanBackedOff(state, level, scanKey)) {
            return Optional.empty();
        }
        QuarryGeometry.StaircaseScanResult scan = timedSiteScan(() -> QuarryGeometry.findNextIncompleteStaircaseCellForLayer(
                site, quarry.layerIndex(), level, quarry.material(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        ));
        recordSiteScan(state, level, scanKey, scan.outcome(), () -> Dropzone.LOGGER.info(
                "[dropzone-quarry] {} layer {} staircase scan at site {} -> {} {}",
                companion.getUUID(), quarry.layerIndex(), site.getBlockPos(), scan.outcome(), scan.pos()
        ));
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            if (quarry.layerIndex() >= site.quarryDepth() - 1) {
                site.markComplete();
                site.release(companion);
                state.clearActiveSite();
                return Optional.empty();
            }
            quarry.setLayerIndex(quarry.layerIndex() + 1);
            quarry.setPhase(DigBuildPhase.DIGGING);
            return findQuarryLayerDigTarget(companion, level, site, state, quarry);
        }
        if (scan.outcome() != TunnelGeometry.ScanOutcome.FOUND) {
            return Optional.empty();
        }
        if (level.getBlockState(scan.pos()).isAir() && !AssignedStorage.hasInCargo(companion, quarry.material().asItem())) {
            if (ChestTripController.isOnCooldown(level, quarry.lastWithdrawAttemptTick())) {
                return Optional.empty();
            }
            quarry.setTrip(QuarryDigState.Trip.WITHDRAWING);
            return Optional.empty();
        }
        state.setBuildTarget(scan.pos(), scan.expectedState());
        return Optional.of(scan.pos());
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveSite(CompanionEntity companion, ServerLevel level, WorkSiteJobType expectedTask) {
        CompanionMiningState state = companion.getMiningState();
        String prefix = "[dropzone-" + expectedTask.name().toLowerCase() + "]";
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0)) {
            Dropzone.LOGGER.info("{} {} lost site at {}: its chunk is not loaded", prefix, companion.getUUID(), sitePos);
            state.clearActiveSite();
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
        if (!site.isOpenForWork()) {
            Dropzone.LOGGER.info("{} {} lets go of site at {}: the player paused it", prefix, companion.getUUID(), sitePos);
            site.release(companion);
            state.clearActiveSite();
            return null;
        }
        if (!ToolSupply.hasOrCanFetch(companion, PickaxeItem.class)) {
            Dropzone.LOGGER.info("{} {} lets go of site at {}: no pickaxe and none to fetch", prefix, companion.getUUID(), sitePos);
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

    public static Optional<BlockPos> findScoutTarget(CompanionEntity companion, LongSupplier nanoClock) {
        Level level = companion.level();
        BlockPos origin = companion.blockPosition();
        CompanionMiningState state = companion.getMiningState();
        int radius = searchRadiusBlocks(companion);
        Optional<BlockPos> home = companion.getHomePos();
        boolean boundToHome = home.isPresent() && companion.getHomeDimension() != null
                && level.dimension().equals(companion.getHomeDimension());
        double workRadiusSqr = (double) companion.getWorkRadius() * companion.getWorkRadius();
        long deadline = nanoClock.getAsLong() + MAX_SCAN_NANOS;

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
                        if (visited % DEADLINE_CHECK_INTERVAL == 0 && visited >= MIN_POSITIONS_BEFORE_DEADLINE && nanoClock.getAsLong() >= deadline) {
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
                        if (nanoClock.getAsLong() >= deadline && !isWithinMineRange(companion, pos)) {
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

    private static boolean isWithinMineRange(CompanionEntity companion, BlockPos pos) {
        return companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= MINE_RANGE_SQR;
    }

    private static boolean isReachable(CompanionEntity companion, BlockPos pos) {
        return isWithinMineRange(companion, pos) || isReachableByPath(companion, pos);
    }

    private static boolean isReachableByPath(CompanionEntity companion, BlockPos pos) {
        if (!companion.canProbePathNow()) {
            return true;
        }
        Path path = companion.probePath(pos, 1, SCOUT_PROBE_RANGE, SCOUT_PROBE_NODES);
        return isUsableMiningPath(companion, path, pos);
    }

    private static boolean isApproachPathUsable(CompanionEntity companion, CompanionMiningState state, @Nullable Path path, BlockPos target) {
        return state.activeSiteTask() == null
                ? isUsableMiningPath(companion, path, target)
                : CompanionEntity.isPathUsable(path, target, MINE_RANGE_SQR);
    }

    private static boolean isUsableMiningPath(CompanionEntity companion, @Nullable Path path, BlockPos target) {
        if (path == null || path.getNodeCount() == 0) {
            return false;
        }
        if (path.canReach()) {
            return true;
        }
        Node end = path.getNode(path.getNodeCount() - 1);
        Vec3 eyeAtEnd = new Vec3(end.x + 0.5D, end.y + companion.getEyeHeight(), end.z + 0.5D);
        return eyeAtEnd.distanceToSqr(Vec3.atCenterOf(target)) <= MINE_RANGE_SQR;
    }

    private static boolean isStillValidTarget(CompanionEntity companion, BlockPos pos) {
        CompanionMiningState state = companion.getMiningState();
        WorkSiteJobType task = state.activeSiteTask();
        BranchBuildState build = state.branchBuildState();
        if (task == WorkSiteJobType.BRANCH && build != null && build.phase() == DigBuildPhase.BUILDING) {
            return isStillValidBuildTarget(companion, pos, WorkSiteJobType.BRANCH, build.settingsVersion());
        }
        if (task == WorkSiteJobType.TUNNEL) {
            return isStillValidDigTarget(companion, pos, WorkSiteJobType.TUNNEL, TunnelGeometry::contains);
        }
        if (task == WorkSiteJobType.BRANCH) {
            return isStillValidDigTarget(companion, pos, WorkSiteJobType.BRANCH, BranchGeometry::contains);
        }
        QuarryDigState quarry = state.quarryDigState();
        if (task == WorkSiteJobType.QUARRY && quarry != null && quarry.phase() == DigBuildPhase.BUILDING) {
            return isStillValidBuildTarget(companion, pos, WorkSiteJobType.QUARRY, quarry.settingsVersion());
        }
        if (task == WorkSiteJobType.QUARRY) {
            return isStillValidDigTarget(companion, pos, WorkSiteJobType.QUARRY, QuarryGeometry::contains);
        }
        return isStillValidScoutTarget(companion, pos);
    }

    private static boolean isStillValidBuildTarget(CompanionEntity companion, BlockPos pos, WorkSiteJobType task, int stateSettingsVersion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        CompanionMiningState state = companion.getMiningState();
        BlockState expected = state.buildExpectedState();
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, serverLevel, task);
        if (expected == null || site == null || !serverLevel.isAreaLoaded(pos, 0)) {
            return false;
        }
        if (stateSettingsVersion != site.settingsVersion()) {
            return false;
        }
        BlockState current = serverLevel.getBlockState(pos);
        if (!current.isAir() && current.getDestroySpeed(serverLevel, pos) < 0) {
            return false;
        }
        return !current.equals(expected);
    }

    private static boolean isStillValidDigTarget(
            CompanionEntity companion, BlockPos pos, WorkSiteJobType task, BiPredicate<WorkSiteMarkerBlockEntity, BlockPos> contains
    ) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, serverLevel, task);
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
        return contains.test(site, pos);
    }

    private static boolean isStillValidScoutTarget(CompanionEntity companion, BlockPos pos) {
        Level level = companion.level();
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return isMinable(companion, state) && companion.hasToolForDrops(PickaxeItem.class, state) && isSafeToMine(level, pos);
    }

    static boolean isMinable(CompanionEntity companion, BlockState state) {
        return isMinable(companion, state, false);
    }

    static boolean isMinable(CompanionEntity companion, BlockState state, boolean forced) {
        if (!OreBlocks.isOre(state)) {
            return false;
        }
        if (forced) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(state.getBlock().asItem());
        if (companion.getWorkJobBlacklist(WorkJob.MINING).contains(id)) {
            return false;
        }
        Set<ResourceLocation> whitelist = companion.getWorkJobWhitelist(WorkJob.MINING);
        return whitelist.isEmpty() || whitelist.contains(id);
    }

    public static boolean isSafeToMine(Level level, BlockPos pos) {
        for (Direction face : FACES) {
            BlockPos neighborPos = pos.relative(face);
            if (!level.isAreaLoaded(neighborPos, 0)) {
                continue;
            }
            BlockState neighbor = level.getBlockState(neighborPos);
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
        if (task == WorkSiteJobType.BRANCH && build != null && build.phase() == DigBuildPhase.BUILDING) {
            if (!level.getBlockState(pos).isAir()) {
                return tryMineTunnelBlock(companion, level, pos);
            }
            return tryPlaceStaircaseBlock(companion, level, pos, state.buildExpectedState(), build.material());
        }
        QuarryDigState quarry = state.quarryDigState();
        if (task == WorkSiteJobType.QUARRY && quarry != null && quarry.phase() == DigBuildPhase.BUILDING) {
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

    private static boolean tryPlaceStaircaseBlock(CompanionEntity companion, ServerLevel level, BlockPos pos, @Nullable BlockState expected, @Nullable Block material) {
        if (expected == null || material == null) {
            return false;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        if (AssignedStorage.extractFromCargo(companion, material.asItem(), 1).isEmpty()) {
            return false;
        }
        level.setBlockAndUpdate(pos, expected);
        return true;
    }

    private static final int RESCUE_DIG_MIN_TICKS = 6;
    private static final int RESCUE_DIG_MAX_TICKS = 80;
    private static final float RESCUE_DIG_CORRECT_TOOL_FACTOR = 30.0F;
    private static final float RESCUE_DIG_WRONG_TOOL_FACTOR = 100.0F;

    public static int ticksToDigForRescue(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        ensureToolEquippedFor(companion, state);
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        float toolSpeed = Math.max(1.0F, tool.getDestroySpeed(state));
        float factor = digsAtTheRightToolPace(tool, state) ? RESCUE_DIG_CORRECT_TOOL_FACTOR : RESCUE_DIG_WRONG_TOOL_FACTOR;
        return Mth.clamp(Mth.ceil(state.getDestroySpeed(level, pos) * factor / toolSpeed), RESCUE_DIG_MIN_TICKS, RESCUE_DIG_MAX_TICKS);
    }

    public static boolean digBlockForRescue(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        return tryMineTunnelBlock(companion, level, pos, false);
    }

    private static boolean isSiteDigTask(@Nullable WorkSiteJobType task) {
        return task == WorkSiteJobType.TUNNEL || task == WorkSiteJobType.BRANCH || task == WorkSiteJobType.QUARRY;
    }

    private static boolean needsBetterPickaxe(ItemStack tool, BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !tool.isCorrectToolForDrops(state);
    }

    private static boolean digsAtTheRightToolPace(ItemStack tool, BlockState state) {
        return !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
    }

    private enum SiteBreak {
        READY,
        WORKING,
        TOO_WEAK
    }

    private static SiteBreak advanceSiteBreak(CompanionEntity companion, ServerLevel level, CompanionMiningState state, BlockPos target) {
        if (!isSiteDigTask(state.activeSiteTask())) {
            return SiteBreak.READY;
        }
        BlockState blockState = level.getBlockState(target);
        if (blockState.isAir()) {
            return SiteBreak.READY;
        }
        if (state.skipsBreakTime() || !state.isBreaking(target)) {
            ensureToolEquippedFor(companion, blockState);
            ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
            if (needsBetterPickaxe(tool, blockState)) {
                announceNeedsBetterPickaxe(companion, level, state, blockState);
                return SiteBreak.TOO_WEAK;
            }
            if (state.skipsBreakTime()) {
                return SiteBreak.READY;
            }
            int required = DigTiming.ticksToBreak(
                    blockState.getDestroySpeed(level, target), tool.getDestroySpeed(blockState), digsAtTheRightToolPace(tool, blockState)
            );
            state.beginBreaking(target, required);
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
        int progress = state.advanceBreaking();
        if (progress % SWING_INTERVAL_TICKS == 1) {
            companion.swing(InteractionHand.MAIN_HAND);
        }
        if (progress % HIT_SOUND_INTERVAL_TICKS == 0) {
            SoundType sound = blockState.getSoundType();
            level.playSound(null, target, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 8.0F, sound.getPitch() * 0.5F);
        }
        if (progress >= state.breakRequiredTicks()) {
            level.destroyBlockProgress(companion.getId(), target, -1);
            state.clearBreaking();
            return SiteBreak.READY;
        }
        level.destroyBlockProgress(companion.getId(), target, DigTiming.crackStage(progress, state.breakRequiredTicks()));
        return SiteBreak.WORKING;
    }

    private static void announceNeedsBetterPickaxe(CompanionEntity companion, ServerLevel level, CompanionMiningState state, BlockState blockState) {
        long now = level.getGameTime();
        long last = state.lastMissingToolNoticeTick();
        if (last != Long.MIN_VALUE && now - last < MISSING_TOOL_NOTICE_TICKS) {
            return;
        }
        state.markMissingToolNotice(now);
        if (companion.getOwner() instanceof Player owner) {
            owner.displayClientMessage(
                    Component.translatable("dropzone.message.mine_no_pickaxe", companion.getDisplayName(), blockState.getBlock().getName()), false
            );
        }
    }

    private static void clearBreakOverlay(CompanionEntity companion, CompanionMiningState state) {
        BlockPos breaking = state.breakingPos();
        if (breaking != null && companion.level() instanceof ServerLevel level) {
            level.destroyBlockProgress(companion.getId(), breaking, -1);
        }
        state.clearBreaking();
    }

    private static void clearStaleBreakOverlay(CompanionEntity companion, ServerLevel level, CompanionMiningState state) {
        BlockPos breaking = state.breakingPos();
        if (breaking != null && !breaking.equals(state.targetPos())) {
            level.destroyBlockProgress(companion.getId(), breaking, -1);
            state.clearBreaking();
        }
    }

    private static void tickPickaxeFetch(CompanionEntity companion, ServerLevel level, CompanionMiningState state) {
        if (state.toolFetchTicks() == 0 && !ToolSupply.beginFetchRoute(companion, level, state.toolVisit(), PickaxeItem.class)) {
            companion.markToolFetchAttempt(level.getGameTime());
            return;
        }
        int ticks = state.incrementToolFetchTicks();
        if (ToolSupply.tick(companion, ticks, PickaxeItem.class, state.toolVisit())) {
            if (!companion.hasToolType(PickaxeItem.class)) {
                companion.markToolFetchAttempt(level.getGameTime());
            }
            state.resetToolFetch();
        }
    }

    private static boolean tryMineTunnelBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        return tryMineTunnelBlock(companion, level, pos, true);
    }

    private static boolean tryMineTunnelBlock(CompanionEntity companion, ServerLevel level, BlockPos pos, boolean requireUsablePickaxe) {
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
        if (requireUsablePickaxe && needsBetterPickaxe(tool, state)) {
            return false;
        }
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

    private static final int STUCK_RECOVERY_MAX_OPEN_CELLS = 400;

    private static final double STUCK_RECOVERY_MAX_OPEN_DISTANCE = 10.0;
    private static final double STUCK_RECOVERY_MAX_OPEN_DISTANCE_SQR = STUCK_RECOVERY_MAX_OPEN_DISTANCE * STUCK_RECOVERY_MAX_OPEN_DISTANCE;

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
                    continue;
                }
                BlockState neighborState = level.getBlockState(neighbor);
                boolean open = neighborState.isAir() || !neighborState.getFluidState().isEmpty();
                if (open) {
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
        if (build.phase() == DigBuildPhase.DIGGING) {
            return true;
        }
        Block material = build.material();
        return material != null && !BranchGeometry.staircaseCellAlreadyMatchesExpected(site, level, pos, material);
    }

    private static boolean leavesCompanionOverAHole(CompanionEntity companion, Level level, BlockPos pos) {
        AABB box = companion.getBoundingBox();
        boolean supportsCompanion = pos.getY() == Mth.floor(box.minY - SUPPORT_PROBE_DEPTH)
                && pos.getX() >= Mth.floor(box.minX) && pos.getX() <= Mth.floor(box.maxX - SUPPORT_PROBE_DEPTH)
                && pos.getZ() >= Mth.floor(box.minZ) && pos.getZ() <= Mth.floor(box.maxZ - SUPPORT_PROBE_DEPTH);
        if (!supportsCompanion) {
            return false;
        }
        BlockPos beneath = pos.below();
        BlockState below = level.getBlockState(beneath);
        return below.getCollisionShape(level, beneath).isEmpty() || !below.getFluidState().isEmpty();
    }

    static boolean tryMineScoutBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        return tryMineScoutBlock(companion, level, pos, false);
    }

    static boolean tryMineScoutBlock(CompanionEntity companion, ServerLevel level, BlockPos pos, boolean forced) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isMinable(companion, state, forced)) {
            return false;
        }
        if (leavesCompanionOverAHole(companion, level, pos)) {
            return false;
        }
        companion.trySwapToToolForDrops(PickaxeItem.class, state);
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!tool.isCorrectToolForDrops(state)) {
            return false;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, companion, tool);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }
        companion.getMiningState().failedTargets().forgetAround(pos);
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

    private static void ensureToolEquippedFor(CompanionEntity companion, BlockState state) {
        companion.trySwapToToolForDrops(diggingToolFor(state), state);
    }

    private static Class<? extends Item> diggingToolFor(BlockState state) {
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            return ShovelItem.class;
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
            return AxeItem.class;
        }
        if (state.is(BlockTags.MINEABLE_WITH_HOE)) {
            return HoeItem.class;
        }
        return PickaxeItem.class;
    }
}
