package com.dorosz.dropzone.ai.mining;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.MiningTask;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;
import com.dorosz.dropzone.worksite.BranchGeometry;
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
            state.setTarget(found.get());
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
                if (state.activeSitePos() != null) {
                    Dropzone.LOGGER.info(
                            "{} {} approaching target {} via waypoint {} (distance {})",
                            logPrefix(state), companion.getUUID(), target, navTarget, Math.sqrt(distanceSqr)
                    );
                }
                companion.getNavigation().moveTo(navTarget.getX() + 0.5D, navTarget.getY() + 0.5D, navTarget.getZ() + 0.5D, SPEED_MODIFIER);
            }
            companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
            publishMiningDebug(companion, serverLevel, target, ticks >= STUCK_WARNING_TICKS);
            if (ticks >= APPROACH_TIMEOUT_TICKS) {
                if (state.activeSitePos() != null) {
                    Dropzone.LOGGER.info("{} {} approach to {} timed out after {} ticks, marking failed", logPrefix(state), companion.getUUID(), target, ticks);
                }
                state.failedTargets().recordFailure(target);
                state.clearTarget();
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
        findTarget(companion, serverLevel).ifPresent(state::setTarget);
    }

    private static String logPrefix(CompanionMiningState state) {
        WorkSiteJobType task = state.activeSiteTask();
        return task == null ? "[dropzone-worksite]" : "[dropzone-" + task.name().toLowerCase() + "]";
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
        WorkSiteJobType task = companion.getMiningState().activeSiteTask();
        if (task == WorkSiteJobType.TUNNEL) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.TUNNEL);
            return site == null ? target : TunnelGeometry.approachWaypoint(site, target);
        }
        if (task == WorkSiteJobType.BRANCH) {
            WorkSiteMarkerBlockEntity site = resolveActiveSite(companion, level, WorkSiteJobType.BRANCH);
            return site == null ? target : BranchGeometry.approachWaypoint(site, target);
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

        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(
                site, level, companion.blockPosition(), state.failedTargets()::isPermanentlyFailed, state.failedTargets()::isRecentlyFailed
        );
        boolean recurringOutcome = scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK
                || scan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        if (!recurringOutcome || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            Dropzone.LOGGER.info("[dropzone-branch] {} scan at site {} -> {} {}", companion.getUUID(), site.getBlockPos(), scan.outcome(), scan.pos());
        }
        if (scan.outcome() == TunnelGeometry.ScanOutcome.COMPLETE) {
            site.release(companion);
            state.clearActiveSite();
        }
        return scan.position();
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
        WorkSiteJobType task = companion.getMiningState().activeSiteTask();
        if (task == WorkSiteJobType.TUNNEL) {
            return isStillValidTunnelTarget(companion, pos);
        }
        if (task == WorkSiteJobType.BRANCH) {
            return isStillValidBranchTarget(companion, pos);
        }
        return isStillValidScoutTarget(companion, pos);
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
        WorkSiteJobType task = companion.getMiningState().activeSiteTask();
        if (task == WorkSiteJobType.TUNNEL || task == WorkSiteJobType.BRANCH) {
            return tryMineTunnelBlock(companion, level, pos);
        }
        return tryMineScoutBlock(companion, level, pos);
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
