package com.dorosz.dropzone.ai.work.mining;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.ai.CompanionTimeOfDay;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.ai.work.WorldSafety;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.dorosz.dropzone.attachment.WorkSiteMarkerLookup;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class MiningJobBehavior implements WorkJobBehavior {
    private static final int[] JOB_TIMER_MINUTES = {5, 10, 15, 30};
    private static final long TORCH_INTERVAL_ROWS = 8L;
    private static final double MOVE_SPEED = 1.0D;
    private static final double INTERACT_RANGE_SQR = 5.0D * 5.0D;
    private static final int MAX_VEIN_SIZE = 32;
    private static final int STUCK_TICKS_THRESHOLD = 60;
    // Longer grace period specifically for "reached a broken ascent step but has no material to fix it with" -
    // a genuinely different situation from the ordinary can't-reach-the-target stall above, which keeps the
    // normal, snappier threshold since it isn't a supplies problem.
    private static final int EMERGENCY_TELEPORT_TICKS_THRESHOLD = 100;
    private static final double VACUUM_RADIUS = 5.0D;

    private enum CellStatus {
        AIR,
        NEEDS_TRAVEL,
        NEEDS_HAZARD_PLUG,
        NEEDS_BREAK_ORE,
        NEEDS_BREAK_FILLER,
        BLOCKED_SAFE_ZONE,
        BLOCKED_UNBREAKABLE,
        BLOCKED_MISSING_TOOL
    }

    private record RowScan(@Nullable BlockPos actionPos, @Nullable CellStatus actionStatus, boolean anyAir, Set<CellStatus> blockedReasons) {
        boolean needsAction() {
            return this.actionStatus != null;
        }

        boolean fullyBlocked() {
            return !this.needsAction() && !this.anyAir && !this.blockedReasons.isEmpty();
        }
    }

    private static final class JobTimerState {
        long sessionStartTick = -1L;
        long yieldedUntilTick = -1L;
        boolean depositingBeforeYield;
    }

    private static final class StuckState {
        @Nullable BlockPos waypoint;
        double bestDistSqr = Double.MAX_VALUE;
        int noProgressTicks;
    }

    private enum MiningEventKind {
        OFF_PATTERN_BREAK,
        STALL_NO_ACTION,
        VEIN_BREAK
    }

    private record MiningEvent(long tick, @Nullable BlockPos target, @Nullable BlockPos brokenPos, MiningEventKind kind) {}

    private static final int MAX_MINING_EVENTS = 12;

    private final WeakHashMap<CompanionEntity, JobTimerState> jobTimers = new WeakHashMap<>();
    private final WeakHashMap<CompanionEntity, Deque<BlockPos>> veins = new WeakHashMap<>();
    private final WeakHashMap<CompanionEntity, StuckState> stuckTrackers = new WeakHashMap<>();
    private final WeakHashMap<CompanionEntity, Deque<MiningEvent>> miningEvents = new WeakHashMap<>();

    @Override
    public boolean isDomainReady(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        // Checked ahead of the Job Timer's own yielded-cooldown window (below) and mirroring tick()'s own
        // ordering: "always come home at night" has to hold even while a companion is resting out a session
        // cooldown away from home, not just while it's actively digging - otherwise a companion that happened
        // to yield somewhere other than home would sit through the whole cooldown ignoring nightfall. Both
        // branches below are pure functions of "is there still a real reason to be ticking" - re-derived fresh
        // every call rather than a stateful flag, so there's nothing for tick() to desync from and nothing for
        // debugReset to clear. Night keeps the job ready until the companion is actually back within the Home
        // safe zone; exhaustion keeps it ready until cargo has nothing left worth depositing.
        if (CompanionTimeOfDay.isNight(level)) {
            return !WorldSafety.isWithinHomeSafeZone(companion, companion.blockPosition());
        }
        long now = level.getGameTime();
        JobTimerState timer = this.timerFor(companion);
        if (now < timer.yieldedUntilTick) {
            return false;
        }
        Optional<WorkSiteMarkerData> data = WorkSiteMarkerLookup.resolve(companion, WorkJob.MINING);
        if (data.isEmpty()) {
            return false;
        }
        WorkSiteMarkerData.Bookmark bookmark = data.get().bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
        if (isExhausted(data.get().miningRules(), bookmark)) {
            return hasDepositableCargo(companion);
        }
        return true;
    }

    @Override
    public void start(CompanionEntity companion) {
        JobTimerState timer = this.timerFor(companion);
        if (timer.sessionStartTick < 0) {
            timer.sessionStartTick = companion.level().getGameTime();
        }
    }

    @Override
    public void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        // Runs regardless of which branch below handles the rest of the tick - cheap, bounded-radius, and a
        // harmless no-op once cargo is full, so there's no reason to gate it behind any of the checks that follow.
        this.vacuumNearbyDrops(companion, level);

        if (CompanionTimeOfDay.isNight(level)) {
            this.tickReturningToDeposit(companion, level);
            return;
        }

        JobTimerState timer = this.timerFor(companion);
        long now = level.getGameTime();
        int jobTimerMinutes = stepValue(companion.getWorkJobSettings(WorkJob.MINING).sliderIndices(), 0, JOB_TIMER_MINUTES, 10);
        long timerTicks = jobTimerMinutes * 60L * 20L;

        if (timer.depositingBeforeYield) {
            if (!hasDepositableCargo(companion)) {
                timer.depositingBeforeYield = false;
                timer.yieldedUntilTick = now + timerTicks;
                return;
            }
            this.tickReturningToDeposit(companion, level);
            return;
        }

        if (timer.sessionStartTick >= 0 && now - timer.sessionStartTick >= timerTicks) {
            timer.sessionStartTick = -1L;
            if (!hasDepositableCargo(companion)) {
                timer.yieldedUntilTick = now + timerTicks;
            } else {
                timer.depositingBeforeYield = true;
                this.tickReturningToDeposit(companion, level);
            }
            return;
        }

        Optional<WorkSiteMarkerLookup.Handle> handleOpt = WorkSiteMarkerLookup.resolveHandle(companion, WorkJob.MINING);
        if (handleOpt.isEmpty()) {
            return;
        }
        WorkSiteMarkerLookup.Handle handle = handleOpt.get();
        WorkSiteMarkerData data = handle.data();
        WorkSiteMarkerData.MiningRules rules = data.miningRules();
        WorkSiteMarkerData.Bookmark bookmark = data.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);

        if (isExhausted(rules, bookmark)) {
            if (hasDepositableCargo(companion)) {
                this.tickReturningToDeposit(companion, level);
            }
            return;
        }

        if (isCargoFull(companion)) {
            this.tickReturningToDeposit(companion, level);
            return;
        }

        BlockPos markerPos = handle.sign().getBlockPos();
        Direction facing = StripTunnel.excavationFacing(handle.sign().getBlockState(), rules);
        List<BlockPos> markerFootprint = StripTunnel.markerFootprint(markerPos, handle.sign().getBlockState());
        Predicate<BlockPos> markerGuard = markerFootprint::contains;

        Deque<BlockPos> vein = this.veinFor(companion);
        if (!vein.isEmpty()) {
            this.tickVein(companion, level, vein, markerGuard);
            return;
        }

        switch (rules.strategy()) {
            case BRANCH -> this.tickBranch(companion, level, handle, data, rules, bookmark, markerPos, facing, markerGuard);
            case QUARRY -> this.tickQuarry(companion, level, handle, data, rules, bookmark, markerPos, facing, markerGuard);
            default -> this.tickStrip(companion, level, handle, data, rules, bookmark, markerPos, facing, markerGuard);
        }
    }

    private void tickStrip(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerLookup.Handle handle, WorkSiteMarkerData data,
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos markerPos, Direction facing,
            Predicate<BlockPos> markerGuard
    ) {
        BlockPos origin = markerPos.relative(facing, 1);
        List<BlockPos> crossSection = StripTunnel.crossSection(origin, facing, rules, bookmark.advanced());
        RowScan scan = this.scanRow(companion, level, crossSection);
        if (scan.needsAction()) {
            BlockPos waypoint = bookmark.advanced() > 0 ? StripTunnel.floorOf(origin, facing, bookmark.advanced() - 1) : markerPos;
            this.act(companion, level, scan.actionPos(), scan.actionStatus(), waypoint, markerGuard);
            return;
        }
        if (scan.fullyBlocked()) {
            return;
        }

        WorkSiteMarkerData.Bookmark advanced = new WorkSiteMarkerData.Bookmark(
                bookmark.advanced() + 1, bookmark.branchPhase(), bookmark.branchPairIndex(), bookmark.branchProgress(), bookmark.floor()
        );
        handle.save(data.withBookmark(companion.getUUID(), advanced));
        this.maybePlaceTorch(companion, level, StripTunnel.floorOf(origin, facing, bookmark.advanced()), bookmark.advanced() + 1L);
    }

    private void tickBranch(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerLookup.Handle handle, WorkSiteMarkerData data,
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos markerPos, Direction facing,
            Predicate<BlockPos> markerGuard
    ) {
        BlockPos origin = markerPos.relative(facing, 1);
        BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, bookmark.floor(), rules.boreHeight());

        List<BlockPos> cells = this.currentBranchCells(rules, bookmark, markerPos, facing);
        RowScan scan = this.scanRow(companion, level, cells);
        if (scan.needsAction()) {
            BlockPos waypoint = this.branchTravelWaypoint(rules, bookmark, markerPos, facing, scan.actionPos());
            Predicate<BlockPos> obstacleGuard = markerGuard;
            if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
                BlockPos pillar = BranchTunnel.shaftCenter(floorOrigin, facing, rules.boreWidth(), BranchTunnel.shaftSide(bookmark.floor()));
                obstacleGuard = obstacleGuard.or(pos -> pos.getX() == pillar.getX() && pos.getZ() == pillar.getZ());
            }
            this.act(companion, level, scan.actionPos(), scan.actionStatus(), waypoint, obstacleGuard);
            return;
        }
        if (scan.fullyBlocked()) {
            return;
        }

        WorkSiteMarkerData.Bookmark next = switch (bookmark.branchPhase()) {
            case TRUNK -> this.advanceBranchTrunk(companion, level, rules, bookmark, floorOrigin, facing);
            case LEFT_BRANCH -> advanceBranchSide(rules, bookmark, true);
            case RIGHT_BRANCH -> advanceBranchSide(rules, bookmark, false);
            case DESCENDING -> this.advanceBranchDescent(companion, level, rules, bookmark, floorOrigin, facing);
        };
        handle.save(data.withBookmark(companion.getUUID(), next));
    }

    private WorkSiteMarkerData.Bookmark advanceBranchTrunk(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerData.MiningRules rules,
            WorkSiteMarkerData.Bookmark bookmark, BlockPos floorOrigin, Direction facing
    ) {
        int completedRows = bookmark.advanced() + 1;
        int maxDistance = Math.max(1, rules.maxDistance());
        if (completedRows < maxDistance) {
            this.maybePlaceTorch(companion, level, StripTunnel.floorOf(floorOrigin, facing, bookmark.advanced()), (long) completedRows);
            return new WorkSiteMarkerData.Bookmark(
                    completedRows, bookmark.branchPhase(), bookmark.branchPairIndex(), bookmark.branchProgress(), bookmark.floor()
            );
        }
        // Trunk fully dug (Priority 1 done) - move on to this floor's side branches (Priority 2) if any still
        // fit, otherwise straight to the descent shaft/exhaustion. Branches are never triggered mid-trunk.
        return nextPhaseAfterTrunk(rules, bookmark, completedRows, 0);
    }

    private static WorkSiteMarkerData.Bookmark advanceBranchSide(
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, boolean left
    ) {
        int completedBranchRows = bookmark.branchProgress() + 1;
        if (completedBranchRows < Math.max(1, rules.branchLength())) {
            return new WorkSiteMarkerData.Bookmark(
                    bookmark.advanced(), bookmark.branchPhase(), bookmark.branchPairIndex(), completedBranchRows, bookmark.floor()
            );
        }
        if (left) {
            return new WorkSiteMarkerData.Bookmark(
                    bookmark.advanced(), WorkSiteMarkerData.BranchPhase.RIGHT_BRANCH, bookmark.branchPairIndex(), 0, bookmark.floor()
            );
        }
        // This branch pair is fully dug (part of Priority 2) - move on to the next pair if one still fits,
        // otherwise the descent shaft/exhaustion, via the same decision the trunk-complete transition uses.
        return nextPhaseAfterTrunk(rules, bookmark, bookmark.advanced(), bookmark.branchPairIndex() + 1);
    }

    private static WorkSiteMarkerData.Bookmark nextPhaseAfterTrunk(
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, int advancedRows, int nextBranchPairIndex
    ) {
        if (nextBranchPairIndex < Math.max(0, rules.totalBranches())
                && BranchTunnel.branchPairFits(rules.boreWidth(), rules.maxDistance(), nextBranchPairIndex)) {
            return new WorkSiteMarkerData.Bookmark(
                    advancedRows, WorkSiteMarkerData.BranchPhase.LEFT_BRANCH, nextBranchPairIndex, 0, bookmark.floor()
            );
        }
        int branchFloors = Math.max(1, rules.branchFloors());
        if (bookmark.floor() + 1 < branchFloors) {
            return new WorkSiteMarkerData.Bookmark(advancedRows, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 0, bookmark.floor());
        }
        return new WorkSiteMarkerData.Bookmark(advancedRows, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, branchFloors);
    }

    private WorkSiteMarkerData.Bookmark advanceBranchDescent(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerData.MiningRules rules,
            WorkSiteMarkerData.Bookmark bookmark, BlockPos floorOrigin, Direction facing
    ) {
        int depth = bookmark.branchProgress();
        BlockPos shaftCenter = BranchTunnel.shaftCenter(floorOrigin, facing, rules.boreWidth(), BranchTunnel.shaftSide(bookmark.floor()));
        this.maybePlaceStep(companion, level, BranchTunnel.descentStep(shaftCenter, depth));
        int nextDepth = depth + 1;
        if (nextDepth >= BranchTunnel.shaftLevelCount(rules.boreHeight())) {
            return new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, bookmark.floor() + 1);
        }
        return new WorkSiteMarkerData.Bookmark(
                bookmark.advanced(), bookmark.branchPhase(), bookmark.branchPairIndex(), nextDepth, bookmark.floor()
        );
    }

    private List<BlockPos> currentBranchCells(
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos markerPos, Direction facing
    ) {
        BlockPos origin = markerPos.relative(facing, 1);
        BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, bookmark.floor(), rules.boreHeight());
        return switch (bookmark.branchPhase()) {
            case TRUNK -> StripTunnel.crossSection(floorOrigin, facing, rules, bookmark.advanced());
            case LEFT_BRANCH -> BranchTunnel.branchCrossSection(
                    BranchTunnel.branchOrigin(
                            floorOrigin, facing, BranchTunnel.branchAnchorRow(rules.boreWidth(), bookmark.branchPairIndex()),
                            true, rules.boreWidth()
                    ),
                    facing, BranchTunnel.branchFacing(facing, true), rules.boreWidth(), rules.boreHeight(), bookmark.branchProgress()
            );
            case RIGHT_BRANCH -> BranchTunnel.branchCrossSection(
                    BranchTunnel.branchOrigin(
                            floorOrigin, facing, BranchTunnel.branchAnchorRow(rules.boreWidth(), bookmark.branchPairIndex()),
                            false, rules.boreWidth()
                    ),
                    facing, BranchTunnel.branchFacing(facing, false), rules.boreWidth(), rules.boreHeight(), bookmark.branchProgress()
            );
            case DESCENDING -> {
                // Only the entrance level (flush against the boreHeight-tall trunk) gets real headroom - every
                // level below stays a single row. descentRing's height extends upward from each level's own
                // floor, and levels are only 1 block apart, so giving two consecutive levels both a tall
                // excavation makes them overlap by (boreHeight - 1) rows: the level below re-mines the level
                // above's own floor, destroying whatever step was just placed there. A lone tall level never
                // overlaps its neighbor, since its extra height only reaches upward into space the level above
                // it (the trunk, for depth 0) already owns.
                int depth = bookmark.branchProgress();
                int ringHeight = depth == 0 ? rules.boreHeight() : 1;
                yield BranchTunnel.descentRing(
                        BranchTunnel.shaftCenter(floorOrigin, facing, rules.boreWidth(), BranchTunnel.shaftSide(bookmark.floor())),
                        ringHeight, depth
                );
            }
        };
    }

    private BlockPos branchTravelWaypoint(
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos markerPos, Direction facing, BlockPos target
    ) {
        BlockPos origin = markerPos.relative(facing, 1);
        BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, bookmark.floor(), rules.boreHeight());
        int anchorRow = BranchTunnel.branchAnchorRow(rules.boreWidth(), bookmark.branchPairIndex());
        return switch (bookmark.branchPhase()) {
            case TRUNK -> {
                if (bookmark.advanced() > 0) {
                    yield StripTunnel.floorOf(floorOrigin, facing, bookmark.advanced() - 1);
                }
                // Floor 0's very first row hasn't been dug yet, so floorOrigin itself (== origin) isn't
                // guaranteed walkable - route through the marker sign instead, guaranteed clear since the owner
                // stood there to place it. Every later floor's fresh trunk restart is different: floorOrigin is
                // already guaranteed clear there, since the descent shaft that just finished lands flush against
                // it (see advanceBranchDescent / BranchTunnel.shaftLevelCount) - routing back up to the original
                // surface marker instead would send the companion on a pointless trip to the surface and back.
                yield bookmark.floor() == 0 ? markerPos : floorOrigin;
            }
            case LEFT_BRANCH -> bookmark.branchProgress() > 0
                    ? StripTunnel.floorOf(
                            BranchTunnel.branchOrigin(floorOrigin, facing, anchorRow, true, rules.boreWidth()),
                            BranchTunnel.branchFacing(facing, true), bookmark.branchProgress() - 1
                    )
                    : StripTunnel.floorOf(floorOrigin, facing, anchorRow);
            case RIGHT_BRANCH -> bookmark.branchProgress() > 0
                    ? StripTunnel.floorOf(
                            BranchTunnel.branchOrigin(floorOrigin, facing, anchorRow, false, rules.boreWidth()),
                            BranchTunnel.branchFacing(facing, false), bookmark.branchProgress() - 1
                    )
                    : StripTunnel.floorOf(floorOrigin, facing, anchorRow);
            case DESCENDING -> {
                BlockPos shaftCenter = BranchTunnel.shaftCenter(floorOrigin, facing, rules.boreWidth(), BranchTunnel.shaftSide(bookmark.floor()));
                if (bookmark.branchProgress() > 0) {
                    yield BranchTunnel.openRingPosition(shaftCenter, bookmark.branchProgress() - 1);
                }
                // Level 0's ring is boreHeight tall (see currentBranchCells), so the cell currently needing
                // travel can sit several rows above the floor - a single fixed waypoint (the floor itself)
                // stops helping the moment the companion actually reaches it, since re-pathing to a point
                // already reached makes no further progress and the companion is left standing there until the
                // stuck fallback eventually fires and starts breaking whatever's nearest instead of the real
                // target. Once the stuck cell is above floor level, projecting its own (X, Z) onto the floor's
                // Y instead always aims at a cell directly below it - guaranteed already-clear, since scanRow
                // works through each ring position's column bottom-to-top, so a higher cell only ever becomes
                // "first pending" once its own floor-level cell is already excavated - genuinely closing the
                // remaining distance instead of camping in place. A floor-level cell itself (levelUp 0) hasn't
                // necessarily been excavated yet, so it keeps the original, always-safe fallback.
                yield target.getY() > floorOrigin.getY()
                        ? new BlockPos(target.getX(), floorOrigin.getY(), target.getZ())
                        : StripTunnel.floorOf(floorOrigin, facing, 0);
            }
        };
    }

    private void tickQuarry(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerLookup.Handle handle, WorkSiteMarkerData data,
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos markerPos, Direction facing,
            Predicate<BlockPos> markerGuard
    ) {
        BlockPos origin = markerPos.relative(facing, 1);
        BlockPos shaftCenter = QuarryTunnel.shaftCenter(origin, facing, rules);

        List<BlockPos> cells = this.currentQuarryCells(rules, bookmark, origin, shaftCenter, facing);
        RowScan scan = this.scanRow(companion, level, cells);
        if (scan.needsAction()) {
            BlockPos waypoint = this.quarryTravelWaypoint(level, rules, bookmark, markerPos, origin, shaftCenter, facing, scan.actionPos());
            Predicate<BlockPos> obstacleGuard = markerGuard;
            if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
                obstacleGuard = obstacleGuard.or(pos -> pos.getX() == shaftCenter.getX() && pos.getZ() == shaftCenter.getZ());
            }
            this.act(companion, level, scan.actionPos(), scan.actionStatus(), waypoint, obstacleGuard);
            return;
        }
        if (scan.fullyBlocked()) {
            return;
        }

        WorkSiteMarkerData.Bookmark next = bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING
                ? this.advanceQuarryDescent(companion, level, bookmark, shaftCenter)
                : this.advanceQuarryLayer(companion, level, rules, bookmark, origin, facing);
        handle.save(data.withBookmark(companion.getUUID(), next));
    }

    // Quarry reuses Branch's Bookmark shape rather than adding new fields: TRUNK means "sweeping the current
    // layer" and DESCENDING means "digging the shaft down one level." LEFT_BRANCH/RIGHT_BRANCH/branchPairIndex
    // are never touched, the same way Strip already leaves every Branch-only bookmark field alone. floor()
    // doubles as both "which layer is active" and "which shaft level to dig/place a step at while descending" -
    // a Quarry descent is always exactly one shaft level per layer transition, so no second counter is needed
    // the way Branch's multi-level per-floor shaft needs branchProgress.
    private List<BlockPos> currentQuarryCells(
            WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos origin, BlockPos shaftCenter, Direction facing
    ) {
        if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
            return BranchTunnel.ringPositions(shaftCenter, bookmark.floor());
        }
        return QuarryTunnel.layerRow(origin, facing, rules, bookmark.floor(), bookmark.advanced());
    }

    // A wide bore width can put the pending cell many blocks off the row's own center line - well outside
    // interact range of any single fixed waypoint (marker, previous row's center, ...) once boreWidth is wide
    // enough that leftSpan/rightSpan alone exceeds a few blocks. Every cell scanned before the target in
    // layerRow's own list order is already resolved - air if actually cleared, permanently blocked otherwise -
    // so searching backward from the target for the nearest AIR one always finds a waypoint at most 1 block
    // away, self-bootstrapping the sweep across any width one adjacent step at a time rather than trying to
    // jump straight there. Mirrors the same "search backward through already-scanned cells for a known-safe
    // one" trick the Branch entrance-ring waypoint fix uses for the identical reason.
    private BlockPos quarryTravelWaypoint(
            ServerLevel level, WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark, BlockPos markerPos,
            BlockPos origin, BlockPos shaftCenter, Direction facing, BlockPos target
    ) {
        if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
            // The previous transition's ring is already fully cleared with its own step placed, so its open
            // edge is a safe staging point at this same layer's Y. Level 0 has no previous ring - the layer
            // that was just fully swept to trigger this very first transition is entirely walkable instead.
            return bookmark.floor() > 0 ? BranchTunnel.openRingPosition(shaftCenter, bookmark.floor() - 1) : origin;
        }
        List<BlockPos> row = QuarryTunnel.layerRow(origin, facing, rules, bookmark.floor(), bookmark.advanced());
        int targetIndex = row.indexOf(target);
        for (int i = targetIndex - 1; i >= 0; i--) {
            if (level.getBlockState(row.get(i)).isAir()) {
                return row.get(i);
            }
        }
        // Nothing in this row is cleared yet (the very first cell of the row needs travel) - fall back to
        // whatever got the companion to this layer in the first place, the same way Branch falls back to its
        // own floor origin/marker before anything has been dug.
        if (bookmark.advanced() > 0) {
            return QuarryTunnel.layerFloorOf(origin, facing, bookmark.floor(), bookmark.advanced() - 1);
        }
        return bookmark.floor() > 0 ? BranchTunnel.openRingPosition(shaftCenter, bookmark.floor() - 1) : markerPos;
    }

    private WorkSiteMarkerData.Bookmark advanceQuarryLayer(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark,
            BlockPos origin, Direction facing
    ) {
        int completedRows = bookmark.advanced() + 1;
        int length = Math.max(1, rules.maxDistance());
        if (completedRows < length) {
            this.maybePlaceTorch(
                    companion, level, QuarryTunnel.layerFloorOf(origin, facing, bookmark.floor(), bookmark.advanced()), (long) completedRows
            );
            return new WorkSiteMarkerData.Bookmark(completedRows, bookmark.branchPhase(), 0, 0, bookmark.floor());
        }
        // This layer is fully swept - descend one level unless the configured depth is already reached, in
        // which case the site is simply exhausted (mirrors Branch's own final-floor handling in nextPhaseAfterTrunk).
        int quarryDepth = Math.max(1, rules.quarryDepth());
        if (bookmark.floor() + 1 >= quarryDepth) {
            return new WorkSiteMarkerData.Bookmark(completedRows, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, quarryDepth);
        }
        return new WorkSiteMarkerData.Bookmark(completedRows, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 0, bookmark.floor());
    }

    private WorkSiteMarkerData.Bookmark advanceQuarryDescent(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerData.Bookmark bookmark, BlockPos shaftCenter
    ) {
        this.maybePlaceStep(companion, level, BranchTunnel.descentStep(shaftCenter, bookmark.floor()));
        return new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, bookmark.floor() + 1);
    }

    @Override
    public void stop(CompanionEntity companion) {
        companion.getNavigation().stop();
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        this.jobTimers.put(companion, new JobTimerState());
        this.stuckTrackers.remove(companion);
        this.miningEvents.remove(companion);
        this.veins.remove(companion);
    }

    public List<String> diagnose(CompanionEntity companion) {
        List<String> lines = new ArrayList<>();
        if (!(companion.level() instanceof ServerLevel level)) {
            lines.add("mining: companion is not in a ServerLevel");
            return lines;
        }
        lines.add("mining: mobGriefing=" + level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING));
        JobTimerState timer = this.timerFor(companion);
        long now = level.getGameTime();
        lines.add("mining: sessionStartTick=" + timer.sessionStartTick
                + " yieldedUntilTick=" + timer.yieldedUntilTick + " now=" + now + " yielded=" + (now < timer.yieldedUntilTick));
        lines.addAll(this.describeMiningEvents(companion, now));
        Optional<WorkSiteMarkerLookup.Handle> handleOpt = WorkSiteMarkerLookup.resolveHandle(companion, WorkJob.MINING);
        if (handleOpt.isEmpty()) {
            lines.add("mining: no resolvable marker (not placed, wrong dimension, chunk not loaded, or attachment missing)");
            return lines;
        }
        WorkSiteMarkerLookup.Handle handle = handleOpt.get();
        WorkSiteMarkerData data = handle.data();
        WorkSiteMarkerData.MiningRules rules = data.miningRules();
        WorkSiteMarkerData.Bookmark bookmark = data.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
        boolean exhausted = isExhausted(rules, bookmark);
        lines.add("mining: rules=" + rules);
        lines.add("mining: bookmark.advanced=" + bookmark.advanced() + " exhausted=" + exhausted);
        if (rules.strategy() == WorkSiteMarkerData.MiningStrategy.BRANCH) {
            lines.add("mining: floor=" + bookmark.floor() + " branchPhase=" + bookmark.branchPhase()
                    + " branchPairIndex=" + bookmark.branchPairIndex() + " branchProgress=" + bookmark.branchProgress());
        }
        if (rules.strategy() == WorkSiteMarkerData.MiningStrategy.QUARRY) {
            lines.add("mining: quarryLayer=" + bookmark.floor() + "/" + rules.quarryDepth()
                    + " phase=" + (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING ? "DESCENDING" : "SWEEPING"));
        }
        lines.add("mining: veinQueueSize=" + this.veinFor(companion).size());

        if (!exhausted) {
            BlockPos markerPos = handle.sign().getBlockPos();
            Direction facing = StripTunnel.excavationFacing(handle.sign().getBlockState(), rules);
            BlockPos origin = markerPos.relative(facing, 1);
            List<BlockPos> cells = switch (rules.strategy()) {
                case BRANCH -> this.currentBranchCells(rules, bookmark, markerPos, facing);
                case QUARRY -> this.currentQuarryCells(rules, bookmark, origin, QuarryTunnel.shaftCenter(origin, facing, rules), facing);
                default -> StripTunnel.crossSection(origin, facing, rules, bookmark.advanced());
            };
            RowScan scan = this.scanRow(companion, level, cells);
            if (scan.needsAction()) {
                lines.add("mining: currentRow action=" + scan.actionStatus() + " at " + scan.actionPos());
            } else if (scan.fullyBlocked()) {
                lines.add("mining: currentRow blocked, will not advance, reasons=" + scan.blockedReasons());
            } else {
                lines.add("mining: currentRow clear, will advance next tick");
            }
        }
        return lines;
    }

    private List<String> describeMiningEvents(CompanionEntity companion, long now) {
        Deque<MiningEvent> events = this.miningEvents.get(companion);
        if (events == null || events.isEmpty()) {
            return List.of("mining: no off-pattern or vein events recorded yet");
        }
        List<String> lines = new ArrayList<>();
        lines.add("mining: recent events (most recent first):");
        for (MiningEvent event : events) {
            long secondsAgo = (now - event.tick()) / 20L;
            String detail = switch (event.kind()) {
                case OFF_PATTERN_BREAK -> "broke " + formatPos(event.brokenPos()) + " while stuck reaching " + formatPos(event.target());
                case STALL_NO_ACTION -> "stuck reaching " + formatPos(event.target()) + ", nothing safe nearby to clear";
                case VEIN_BREAK -> "followed a vein to " + formatPos(event.brokenPos());
            };
            lines.add("  - " + secondsAgo + "s ago: " + event.kind() + " " + detail);
        }
        return lines;
    }

    private CellStatus classify(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return CellStatus.AIR;
        }
        if (WorldSafety.isWithinHomeSafeZone(companion, pos)) {
            return CellStatus.BLOCKED_SAFE_ZONE;
        }
        if (state.getDestroySpeed(level, pos) < 0) {
            return CellStatus.BLOCKED_UNBREAKABLE;
        }
        boolean isOre = isWantedOre(companion, state);
        if (isOre && !companion.tryEquipPickaxe(state)) {
            return CellStatus.BLOCKED_MISSING_TOOL;
        }
        if (companion.distanceToSqr(Vec3.atCenterOf(pos)) > INTERACT_RANGE_SQR) {
            return CellStatus.NEEDS_TRAVEL;
        }
        if (findAdjacentLava(level, pos) != null) {
            return CellStatus.NEEDS_HAZARD_PLUG;
        }
        return isOre ? CellStatus.NEEDS_BREAK_ORE : CellStatus.NEEDS_BREAK_FILLER;
    }

    private RowScan scanRow(CompanionEntity companion, ServerLevel level, List<BlockPos> crossSection) {
        BlockPos actionPos = null;
        CellStatus actionStatus = null;
        BlockPos travelPos = null;
        CellStatus travelStatus = null;
        boolean anyAir = false;
        Set<CellStatus> blockedReasons = EnumSet.noneOf(CellStatus.class);
        for (BlockPos cell : crossSection) {
            CellStatus status = this.classify(companion, level, cell);
            switch (status) {
                case AIR -> anyAir = true;
                case BLOCKED_SAFE_ZONE, BLOCKED_UNBREAKABLE, BLOCKED_MISSING_TOOL -> blockedReasons.add(status);
                case NEEDS_TRAVEL -> {
                    if (travelStatus == null) {
                        travelPos = cell;
                        travelStatus = status;
                    }
                }
                default -> {
                    if (actionStatus == null) {
                        actionPos = cell;
                        actionStatus = status;
                    }
                }
            }
        }
        if (actionStatus != null) {
            return new RowScan(actionPos, actionStatus, anyAir, blockedReasons);
        }
        return new RowScan(travelPos, travelStatus, anyAir, blockedReasons);
    }

    private void act(
            CompanionEntity companion, ServerLevel level, BlockPos pos, CellStatus status, BlockPos travelWaypoint,
            Predicate<BlockPos> obstacleGuard
    ) {
        switch (status) {
            case NEEDS_TRAVEL -> this.travelToward(companion, level, travelWaypoint, obstacleGuard);
            case NEEDS_HAZARD_PLUG -> this.plugHazard(companion, level, pos);
            case NEEDS_BREAK_ORE -> this.breakOreAndDiscoverVein(companion, level, pos);
            case NEEDS_BREAK_FILLER -> this.breakFiller(companion, level, pos);
            case AIR, BLOCKED_SAFE_ZONE, BLOCKED_UNBREAKABLE, BLOCKED_MISSING_TOOL -> {
            }
        }
    }

    private void travelToward(CompanionEntity companion, ServerLevel level, BlockPos pos, Predicate<BlockPos> obstacleGuard) {
        if (this.noProgressTowards(companion, pos)) {
            // breakNearestObstacle can itself do nothing - stuck somewhere already fully excavated, with no
            // walkable route AND nothing nearby left to break (e.g. returning through an old dig toward a
            // target that moved elsewhere after a reset or a resize). Every waypoint this file ever hands to
            // travelToward is clear to walk into, but "clear" says nothing about what - if anything - is still
            // solid underneath it: a Quarry column a previous, deeper dig already hollowed out all the way down
            // has nothing but open air below this exact spot. Landing on the nearest solid floor below instead
            // of the waypoint's own raw Y keeps this genuinely last-resort teleport from turning into a fatal
            // fall - the only way out of a spot with no other recourse should never itself be lethal.
            if (!this.breakNearestObstacle(companion, level, obstacleGuard, pos)) {
                BlockPos landing = findSafeLandingBelow(level, pos);
                companion.teleportTo(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
            }
            return;
        }

        PathNavigation navigation = companion.getNavigation();
        if (!navigation.isDone()) {
            return;
        }
        Path path = navigation.createPath(pos, 0);
        if (path != null) {
            navigation.moveTo(path, MOVE_SPEED);
        }
    }

    private boolean noProgressTowards(CompanionEntity companion, BlockPos target) {
        return this.noProgressTowards(companion, target, STUCK_TICKS_THRESHOLD);
    }

    // Threshold is explicit here (rather than always STUCK_TICKS_THRESHOLD) so a repair trip stuck on "adjacent
    // to a broken step but out of material" can wait a longer, dedicated grace period before giving up - a
    // genuinely different situation from the ordinary can't-reach-the-target stall, which keeps the snappier
    // default threshold.
    private boolean noProgressTowards(CompanionEntity companion, BlockPos target, int stuckThreshold) {
        StuckState stuck = this.stuckFor(companion);
        double distSqr = companion.distanceToSqr(Vec3.atCenterOf(target));
        if (!target.equals(stuck.waypoint) || distSqr < stuck.bestDistSqr) {
            stuck.waypoint = target;
            stuck.bestDistSqr = distSqr;
            stuck.noProgressTicks = 0;
            return false;
        }
        stuck.noProgressTicks++;
        if (stuck.noProgressTicks > stuckThreshold) {
            stuck.noProgressTicks = 0;
            stuck.bestDistSqr = Double.MAX_VALUE;
            return true;
        }
        return false;
    }

    // Scans straight down from pos for the first solid block and returns the cell on top of it - pos itself if
    // it already has solid footing (the overwhelmingly common case for every non-Quarry waypoint, and for a
    // Quarry column that was never previously dug out from above). Bounded generously past the deepest a
    // Quarry can legally reach (MAX_QUARRY_DEPTH) so a genuinely bottomless column (should never happen inside
    // a real world's build limits) still terminates rather than scanning forever.
    private static BlockPos findSafeLandingBelow(ServerLevel level, BlockPos pos) {
        BlockPos floor = pos.below();
        int searched = 0;
        while (floor.getY() > level.getMinBuildHeight() && searched < 384 && level.getBlockState(floor).isAir()) {
            floor = floor.below();
            searched++;
        }
        return floor.above();
    }

    // Returns whether it actually found and acted on something, so travelToward knows whether this genuinely
    // resolved the stall or left the companion with no recourse but a teleport.
    private boolean breakNearestObstacle(CompanionEntity companion, ServerLevel level, Predicate<BlockPos> obstacleGuard, BlockPos stuckTarget) {
        BlockPos base = companion.blockPosition();
        BlockPos bestPos = null;
        CellStatus bestStatus = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos candidate = base.offset(dx, dy, dz);
                    if (obstacleGuard.test(candidate)) {
                        continue;
                    }
                    CellStatus status = this.classify(companion, level, candidate);
                    if (status == CellStatus.NEEDS_BREAK_FILLER || status == CellStatus.NEEDS_BREAK_ORE
                            || status == CellStatus.NEEDS_HAZARD_PLUG) {
                        double distSqr = companion.distanceToSqr(Vec3.atCenterOf(candidate));
                        if (distSqr < bestDistSqr) {
                            bestPos = candidate;
                            bestStatus = status;
                            bestDistSqr = distSqr;
                        }
                    }
                }
            }
        }
        this.recordMiningEvent(
                companion, bestPos != null ? MiningEventKind.OFF_PATTERN_BREAK : MiningEventKind.STALL_NO_ACTION, stuckTarget, bestPos
        );
        this.notifyMiningDebugIfEnabled(companion, level, stuckTarget, bestPos);
        if (bestPos == null) {
            return false;
        }
        this.act(companion, level, bestPos, bestStatus, bestPos, pos -> false);
        return true;
    }

    private void notifyMiningDebugIfEnabled(
            CompanionEntity companion, ServerLevel level, BlockPos stuckTarget, @Nullable BlockPos brokenPos
    ) {
        if (!(companion.getOwner() instanceof ServerPlayer owner) || !DebugSettings.isMiningDebugEnabled(owner.getUUID())) {
            return;
        }
        BlockPos particlePos = brokenPos != null ? brokenPos : companion.blockPosition();
        level.sendParticles(
                ParticleTypes.SMOKE, particlePos.getX() + 0.5, particlePos.getY() + 0.5, particlePos.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.01
        );
        String message = brokenPos != null
                ? "Mining stuck reaching " + formatPos(stuckTarget) + " - broke a block at " + formatPos(brokenPos) + " instead"
                : "Mining stuck reaching " + formatPos(stuckTarget) + " - nothing safe nearby to clear";
        owner.displayClientMessage(Component.literal(message), true);
    }

    private void recordMiningEvent(
            CompanionEntity companion, MiningEventKind kind, @Nullable BlockPos target, @Nullable BlockPos brokenPos
    ) {
        Deque<MiningEvent> events = this.miningEvents.computeIfAbsent(companion, ignored -> new ArrayDeque<>());
        events.addFirst(new MiningEvent(companion.level().getGameTime(), target, brokenPos, kind));
        while (events.size() > MAX_MINING_EVENTS) {
            events.removeLast();
        }
    }

    private static String formatPos(BlockPos pos) {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }

    private StuckState stuckFor(CompanionEntity companion) {
        return this.stuckTrackers.computeIfAbsent(companion, ignored -> new StuckState());
    }

    private void plugHazard(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockPos lavaPos = findAdjacentLava(level, pos);
        if (lavaPos == null) {
            return;
        }
        consumeBuildingBlock(companion).ifPresent(state -> level.setBlockAndUpdate(lavaPos, state));
    }

    private void breakAndCollect(CompanionEntity companion, ServerLevel level, BlockPos pos, boolean collectDrops) {
        BlockState state = level.getBlockState(pos);
        BlockEntity blockEntity = collectDrops && state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        List<ItemStack> drops = collectDrops
                ? Block.getDrops(state, level, pos, blockEntity, companion, companion.getItemBySlot(EquipmentSlot.MAINHAND))
                : List.of();

        companion.swing(InteractionHand.MAIN_HAND);
        level.destroyBlock(pos, false, companion);
        for (ItemStack drop : drops) {
            ItemStack remainder = companion.getInventory().addItem(drop);
            if (!remainder.isEmpty()) {
                Containers.dropItemStack(level, companion.getX(), companion.getY(), companion.getZ(), remainder);
            }
        }
    }

    private void breakOre(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        this.breakAndCollect(companion, level, pos, true);
    }

    private void breakOreAndDiscoverVein(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        Item oreItem = level.getBlockState(pos).getBlock().asItem();
        this.breakOre(companion, level, pos);
        List<BlockPos> vein = findConnectedVein(level, pos, oreItem, companion);
        if (!vein.isEmpty()) {
            this.veinFor(companion).addAll(vein);
        }
    }

    private void tickVein(CompanionEntity companion, ServerLevel level, Deque<BlockPos> vein, Predicate<BlockPos> markerGuard) {
        BlockPos pos = vein.peekFirst();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || WorldSafety.isWithinHomeSafeZone(companion, pos) || state.getDestroySpeed(level, pos) < 0) {
            vein.pollFirst();
            return;
        }
        if (!companion.tryEquipPickaxe(state)) {
            vein.pollFirst();
            return;
        }
        if (companion.distanceToSqr(Vec3.atCenterOf(pos)) > INTERACT_RANGE_SQR) {
            this.travelToward(companion, level, pos, markerGuard);
            return;
        }
        if (findAdjacentLava(level, pos) != null) {
            this.plugHazard(companion, level, pos);
            return;
        }
        this.breakOre(companion, level, pos);
        this.recordMiningEvent(companion, MiningEventKind.VEIN_BREAK, null, pos);
        vein.pollFirst();
    }

    // Filler is collected only when it matches the active Construction Material Filter - everything else keeps
    // being fully discarded, exactly as before this stage. This is what makes "Any Solid Block" mode actually
    // true (the companion genuinely ends up carrying stone/dirt/deepslate) rather than aspirational.
    private void breakFiller(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        Item asItem = level.getBlockState(pos).getBlock().asItem();
        boolean collectible = asItem != Items.AIR && matchesBuildingFilter(companion, asItem);
        this.breakAndCollect(companion, level, pos, collectible);
    }

    private void maybePlaceTorch(CompanionEntity companion, ServerLevel level, BlockPos floorPos, long completedRows) {
        if (completedRows % TORCH_INTERVAL_ROWS != 0) {
            return;
        }
        if (!level.getBlockState(floorPos).isAir() || level.getMaxLocalRawBrightness(floorPos) >= 8) {
            return;
        }
        if (consumeOne(companion, Items.TORCH)) {
            level.setBlockAndUpdate(floorPos, Blocks.TORCH.defaultBlockState());
        }
    }

    // Returns true once the cell is solid - either it already was, or a matching building block was just
    // consumed and placed there - and false only when the cell is still air for lack of usable material. The
    // ascent-repair path (see repairAscentStep) relies on this to tell "fixed" apart from "still broken."
    private boolean maybePlaceStep(CompanionEntity companion, ServerLevel level, BlockPos cell) {
        if (!level.getBlockState(cell).isAir()) {
            return true;
        }
        Optional<BlockState> material = consumeBuildingBlock(companion);
        material.ifPresent(state -> level.setBlockAndUpdate(cell, state));
        return material.isPresent();
    }

    private static boolean isExhausted(WorkSiteMarkerData.MiningRules rules, WorkSiteMarkerData.Bookmark bookmark) {
        return switch (rules.strategy()) {
            case BRANCH -> bookmark.floor() >= Math.max(1, rules.branchFloors());
            case QUARRY -> bookmark.floor() >= Math.max(1, rules.quarryDepth());
            default -> StripTunnel.isExhausted(rules, bookmark.advanced());
        };
    }

    private void tickReturningToDeposit(CompanionEntity companion, ServerLevel level) {
        Optional<WorkSiteMarkerLookup.Handle> handleOpt = WorkSiteMarkerLookup.resolveHandle(companion, WorkJob.MINING);
        WorkSiteMarkerData.MiningRules rules = handleOpt.map(handle -> handle.data().miningRules()).orElse(null);

        if (handleOpt.isPresent()) {
            WorkSiteMarkerLookup.Handle handle = handleOpt.get();
            WorkSiteMarkerData.Bookmark bookmark = handle.data().bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            BlockPos markerPos = handle.sign().getBlockPos();
            Direction facing = StripTunnel.excavationFacing(handle.sign().getBlockState(), rules);
            if (this.tryRepairAscent(companion, level, rules, markerPos, facing, bookmark.floor())) {
                return;
            }
        }

        // Prefer the assigned chest (and only deposit if one resolves) but fall back to the plain home
        // position when no chest is set up at all - "return to base" has to work even before the owner has
        // gotten around to assigning a deposit chest, not silently no-op forever.
        Optional<Container> chest = AssignedStorage.resolveChest(companion);
        BlockPos target = chest.isPresent() ? companion.getHomeChestPos().orElse(null) : null;
        if (target == null) {
            target = companion.getHomePos().orElse(null);
        }
        if (target == null) {
            return;
        }
        if (companion.distanceToSqr(Vec3.atCenterOf(target)) <= INTERACT_RANGE_SQR) {
            chest.ifPresent(container -> AssignedStorage.depositAll(companion, container, stack -> isReservedSupply(companion, stack)));
            return;
        }
        if (this.noProgressTowards(companion, target)) {
            companion.teleportTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
            return;
        }
        PathNavigation navigation = companion.getNavigation();
        if (navigation.isDone()) {
            Path path = navigation.createPath(target, 0);
            if (path != null) {
                navigation.moveTo(path, MOVE_SPEED);
            }
        }
    }

    // Only checked once an actual return trip (tickReturningToDeposit) is already under way - a shaft below the
    // companion's current floor legitimately has air steps mid-descent (they aren't placed until the companion
    // passes through), so checking this during ordinary forward digging would constantly (and wrongly) redirect
    // the companion backward to "fix" gaps that are simply not built yet. Returns true (and has already driven
    // one step of travel/repair/teleport) when a broken step took priority this tick.
    private boolean tryRepairAscent(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerData.MiningRules rules, BlockPos markerPos, Direction facing,
            int currentFloor
    ) {
        Optional<BlockPos> brokenStep = switch (rules.strategy()) {
            case BRANCH -> findBrokenBranchAscentStep(rules, markerPos, facing, currentFloor, level);
            case QUARRY -> findBrokenQuarryAscentStep(rules, markerPos, facing, currentFloor, level);
            default -> Optional.empty();
        };
        if (brokenStep.isEmpty()) {
            return false;
        }
        this.repairAscentStep(companion, level, brokenStep.get());
        return true;
    }

    // Walks every shaft between the companion's current floor and the surface, nearest to the companion first,
    // and returns the first missing step found. currentFloor is exactly "how many floors down this companion is
    // currently working," re-derived fresh like everything else in this file - no new state needed.
    private static Optional<BlockPos> findBrokenBranchAscentStep(
            WorkSiteMarkerData.MiningRules rules, BlockPos markerPos, Direction facing, int currentFloor, ServerLevel level
    ) {
        if (currentFloor <= 0) {
            return Optional.empty();
        }
        BlockPos origin = markerPos.relative(facing, 1);
        for (int f = currentFloor - 1; f >= 0; f--) {
            BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, f, rules.boreHeight());
            BlockPos shaftCenter = BranchTunnel.shaftCenter(floorOrigin, facing, rules.boreWidth(), BranchTunnel.shaftSide(f));
            int levels = BranchTunnel.shaftLevelCount(rules.boreHeight());
            for (int levelDown = levels - 1; levelDown >= 0; levelDown--) {
                BlockPos step = BranchTunnel.descentStep(shaftCenter, levelDown);
                if (level.getBlockState(step).isAir()) {
                    return Optional.of(step);
                }
            }
        }
        return Optional.empty();
    }

    // Quarry has exactly one shaft spanning its whole depth (no per-floor split the way Branch has), so this
    // walks its already-dug levels directly - currentFloor - 1 down to 0 - with no outer per-floor loop.
    private static Optional<BlockPos> findBrokenQuarryAscentStep(
            WorkSiteMarkerData.MiningRules rules, BlockPos markerPos, Direction facing, int currentFloor, ServerLevel level
    ) {
        if (currentFloor <= 0) {
            return Optional.empty();
        }
        BlockPos origin = markerPos.relative(facing, 1);
        BlockPos shaftCenter = QuarryTunnel.shaftCenter(origin, facing, rules);
        for (int levelDown = currentFloor - 1; levelDown >= 0; levelDown--) {
            BlockPos step = BranchTunnel.descentStep(shaftCenter, levelDown);
            if (level.getBlockState(step).isAir()) {
                return Optional.of(step);
            }
        }
        return Optional.empty();
    }

    // Travels to a broken step and repairs it, or - once genuinely adjacent and out of material - waits out a
    // dedicated grace period before teleporting home rather than stalling forever. No obstacle-breaking fallback
    // here: a repair trip should never start mining through walls, it either paths there normally or teleports.
    private void repairAscentStep(CompanionEntity companion, ServerLevel level, BlockPos step) {
        if (companion.distanceToSqr(Vec3.atCenterOf(step)) > INTERACT_RANGE_SQR) {
            if (this.noProgressTowards(companion, step)) {
                companion.getHomePos().ifPresent(pos -> companion.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
                return;
            }
            PathNavigation navigation = companion.getNavigation();
            if (navigation.isDone()) {
                Path path = navigation.createPath(step, 0);
                if (path != null) {
                    navigation.moveTo(path, MOVE_SPEED);
                }
            }
            return;
        }
        if (this.maybePlaceStep(companion, level, step)) {
            return;
        }
        if (this.noProgressTowards(companion, step, EMERGENCY_TELEPORT_TICKS_THRESHOLD)) {
            companion.getHomePos().ifPresent(pos -> companion.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
        }
    }

    // Picks up any dropped item within VACUUM_RADIUS blocks - the companion's own overflow drops from a break
    // that happened while cargo was briefly full, or anything else lying nearby. Cheap, bounded-radius, and a
    // harmless no-op against an already-full inventory, so it needs no extra gating.
    private void vacuumNearbyDrops(CompanionEntity companion, ServerLevel level) {
        for (ItemEntity itemEntity : level.getEntitiesOfClass(ItemEntity.class, companion.getBoundingBox().inflate(VACUUM_RADIUS))) {
            if (!itemEntity.isAlive() || itemEntity.getItem().isEmpty()) {
                continue;
            }
            ItemStack remainder = companion.getInventory().addItem(itemEntity.getItem());
            if (remainder.isEmpty()) {
                itemEntity.discard();
            } else {
                itemEntity.setItem(remainder);
            }
        }
    }

    // The one place every hardcoded "cobblestone for construction" reference used to live. Any Solid Block mode
    // accepts any placeable block the companion is carrying; Custom mode restricts to the configured
    // BuildingMaterial set. Either way, a whitelisted ore item (however it ended up in cargo) and torches are
    // never treated as construction material - the filter is about spare filler, never valuable or lighting stock.
    private static boolean matchesBuildingFilter(CompanionEntity companion, Item item) {
        if (item == Items.TORCH || Block.byItem(item) == Blocks.AIR) {
            return false;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        if (companion.getWorkJobWhitelist(WorkJob.MINING).contains(key)) {
            return false;
        }
        if (companion.isMiningAnyBuildingBlock()) {
            return true;
        }
        ItemStack probe = new ItemStack(item);
        for (WorkSiteMarkerData.BuildingMaterial material : companion.getMiningBuildingMaterials()) {
            if (material.matches(probe)) {
                return true;
            }
        }
        return false;
    }

    private static Optional<BlockState> consumeBuildingBlock(CompanionEntity companion) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && matchesBuildingFilter(companion, stack.getItem())) {
                Item item = stack.getItem();
                stack.shrink(1);
                inventory.setItem(slot, stack);
                return Optional.of(Block.byItem(item).defaultBlockState());
            }
        }
        return Optional.empty();
    }

    private static boolean isReservedSupply(CompanionEntity companion, ItemStack stack) {
        return stack.is(Items.TORCH) || matchesBuildingFilter(companion, stack.getItem());
    }

    private JobTimerState timerFor(CompanionEntity companion) {
        return this.jobTimers.computeIfAbsent(companion, ignored -> new JobTimerState());
    }

    private Deque<BlockPos> veinFor(CompanionEntity companion) {
        return this.veins.computeIfAbsent(companion, ignored -> new ArrayDeque<>());
    }

    private static boolean isCargoFull(CompanionEntity companion) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasDepositableCargo(CompanionEntity companion) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && !isReservedSupply(companion, stack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean consumeOne(CompanionEntity companion, Item item) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                stack.shrink(1);
                inventory.setItem(slot, stack);
                return true;
            }
        }
        return false;
    }

    private static boolean isWantedOre(CompanionEntity companion, BlockState state) {
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) {
            return false;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        return companion.getWorkJobWhitelist(WorkJob.MINING).contains(key) && !companion.getWorkJobBlacklist(WorkJob.MINING).contains(key);
    }

    private static List<BlockPos> findConnectedVein(ServerLevel level, BlockPos start, Item oreItem, CompanionEntity companion) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        visited.add(start);
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(start);

        while (!frontier.isEmpty() && found.size() < MAX_VEIN_SIZE) {
            BlockPos current = frontier.poll();
            for (Direction direction : Direction.values()) {
                if (found.size() >= MAX_VEIN_SIZE) {
                    break;
                }
                BlockPos neighbor = current.relative(direction);
                if (!visited.add(neighbor) || !level.isAreaLoaded(neighbor, 0)) {
                    continue;
                }
                BlockState state = level.getBlockState(neighbor);
                if (state.getBlock().asItem() != oreItem) {
                    continue;
                }
                if (WorldSafety.isWithinHomeSafeZone(companion, neighbor)) {
                    continue;
                }
                found.add(neighbor);
                frontier.add(neighbor);
            }
        }
        return found;
    }

    @Nullable
    private static BlockPos findAdjacentLava(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (level.getFluidState(neighbor).is(FluidTags.LAVA)) {
                return neighbor;
            }
        }
        return null;
    }

    private static int stepValue(int[] sliderIndices, int position, int[] steps, int fallback) {
        if (position >= sliderIndices.length) {
            return fallback;
        }
        int index = sliderIndices[position];
        if (index < 0 || index >= steps.length) {
            return fallback;
        }
        return steps[index];
    }
}
