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
            if (StaircaseSupplyController.tick(companion, ticks, build.material(), build::setMaterial)) {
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
                    ? StaircaseSupplyController.tick(companion, ticks, quarry.material(), quarry::setMaterial)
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
        Optional<BlockPos> next = findTarget(companion, serverLevel);
        if (next.isPresent() && !next.get().equals(state.targetPos())) {
            state.setTarget(next.get());
        }
    }

    private static String logPrefix(CompanionMiningState state) {
        WorkSiteJobType task = state.activeSiteTask();
        return task == null ? "[dropzone-worksite]" : "[dropzone-" + task.name().toLowerCase() + "]";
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

    private static boolean isFreeRoamMiningEnabled(CompanionEntity companion) {
        boolean[] toggles = companion.getWorkJobSettings(WorkJob.MINING).taskToggles();
        return FREE_ROAM_TOGGLE_INDEX >= toggles.length || toggles[FREE_ROAM_TOGGLE_INDEX];
    }

    private static Optional<BlockPos> findTunnelTarget(CompanionEntity companion, ServerLevel level) {
        CompanionMiningState state = companion.getMiningState();
        if (state.activeSiteTask() != null && state.activeSiteTask() != WorkSiteJobType.TUNNEL) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.TUNNEL);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkJob.MINING, WorkSiteJobType.TUNNEL, companion.getWorkRadius()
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
            Dropzone.LOGGER.info("[dropzone-tunnel] {} scan at site {} -> {} {}", companion.getUUID(), site.getBlockPos(), scan.outcome(), scan.pos());
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            site.markComplete();
            site.release(companion);
            state.clearActiveSite();
        }
        return scan.position();
    }

    private static Optional<BlockPos> findBranchTarget(CompanionEntity companion, ServerLevel level) {
        CompanionMiningState state = companion.getMiningState();
        if (state.activeSiteTask() != null && state.activeSiteTask() != WorkSiteJobType.BRANCH) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.BRANCH);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkJob.MINING, WorkSiteJobType.BRANCH, companion.getWorkRadius()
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
        if (build.settingsVersion() != site.settingsVersion()) {
            build.resetForSettingsChange(site.settingsVersion());
        }
        if (build.phase() == BranchBuildState.Phase.BUILDING) {
            return findStaircaseBuildTarget(companion, level, site, state, build);
        }
        return findFloorDigTarget(companion, level, site, state, build);
    }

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
                    companion, level, WorkJob.MINING, WorkSiteJobType.QUARRY, companion.getWorkRadius()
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
        if (quarry.settingsVersion() != site.settingsVersion()) {
            quarry.resetForSettingsChange(site.settingsVersion());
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
