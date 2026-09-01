package com.dorosz.dropzone.worksite;

import java.util.Optional;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class TunnelGeometry {
    private TunnelGeometry() {}

    public record Bounds(BlockPos min, BlockPos max) {
        public static Bounds of(BlockPos corner1, BlockPos corner2) {
            int minX = Math.min(corner1.getX(), corner2.getX());
            int minY = Math.min(corner1.getY(), corner2.getY());
            int minZ = Math.min(corner1.getZ(), corner2.getZ());
            int maxX = Math.max(corner1.getX(), corner2.getX());
            int maxY = Math.max(corner1.getY(), corner2.getY());
            int maxZ = Math.max(corner1.getZ(), corner2.getZ());
            return new Bounds(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
        }
    }

    public static Direction forward(WorkSiteMarkerBlockEntity site) {
        // FACING follows furnace convention and points back at the placer, not into the
        // wall they were looking at - the dig direction is the opposite of that.
        return site.getBlockState().getValue(WorkSiteMarkerBlock.FACING).getOpposite();
    }

    public static Direction side(WorkSiteMarkerBlockEntity site) {
        return forward(site).getClockWise();
    }

    public static BlockPos origin(WorkSiteMarkerBlockEntity site) {
        Direction forward = forward(site);
        Direction side = forward.getClockWise();
        return site.getBlockPos()
                .relative(forward, site.offsetForward())
                .relative(side, site.offsetSide())
                .above(site.offsetVertical());
    }

    public static Bounds compute(WorkSiteMarkerBlockEntity site) {
        Direction forward = forward(site);
        Direction side = side(site);
        BlockPos origin = origin(site);

        BlockPos corner1 = origin.relative(side, -leftSpan(site));
        BlockPos corner2 = origin.relative(side, rightSpan(site))
                .relative(forward, site.length() - 1)
                .above(site.height() - 1);

        int minX = Math.min(corner1.getX(), corner2.getX());
        int minY = Math.min(corner1.getY(), corner2.getY());
        int minZ = Math.min(corner1.getZ(), corner2.getZ());
        int maxX = Math.max(corner1.getX(), corner2.getX());
        int maxY = Math.max(corner1.getY(), corner2.getY());
        int maxZ = Math.max(corner1.getZ(), corner2.getZ());

        return new Bounds(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
    }

    /**
     * O(1) check for whether {@code pos} falls inside the site's current dig volume, by projecting
     * it onto the forward/side/up axes rather than materializing and scanning every position -
     * cheap enough to call every tick while a companion approaches a target.
     */
    public static boolean contains(WorkSiteMarkerBlockEntity site, BlockPos pos) {
        Direction forward = forward(site);
        Direction side = side(site);
        BlockPos origin = origin(site);

        int dx = pos.getX() - origin.getX();
        int dy = pos.getY() - origin.getY();
        int dz = pos.getZ() - origin.getZ();

        int f = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();
        int s = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();

        return f >= 0 && f < site.length()
                && dy >= 0 && dy < site.height()
                && s >= -leftSpan(site) && s <= rightSpan(site);
    }

    /**
     * A navigation waypoint on the tunnel's own floor, one step back (toward the entrance) from
     * the target's forward/side column. Since mining proceeds nearest-to-farthest, everything
     * behind the current target has already been cleared - so this position is always open,
     * walkable, and reachable only through the tunnel itself. Handing this to the pathfinder
     * instead of the raw target matters because a target embedded in unbroken rock has no open
     * approach yet: a plain distance check can be satisfied by a point outside the hill entirely
     * (e.g. its surface passing near the target in a straight line, with solid rock in between),
     * and a general-purpose pathfinder can find and walk to that point even though "mining" from
     * there would silently reach through a wall. Aiming at an already-open interior position
     * instead has no such shortcut: nothing outside the tunnel is closer to a block of air
     * surrounded by solid rock than the tunnel itself is.
     * <p>
     * Deliberately projects onto the floor (height 0) rather than reusing the target's own height:
     * a target near the ceiling produces a waypoint up in open air with no floor beneath it for
     * ground-based navigation to path to at all, which is exactly the kind of block real reports
     * described as silently skipped ("ignoring the block above it") - the floor at that column is
     * always a real, already-cleared, standable surface, and {@code MINE_RANGE} comfortably covers
     * the remaining vertical reach up to the tallest allowed tunnel from there.
     */
    public static BlockPos approachWaypoint(WorkSiteMarkerBlockEntity site, BlockPos target) {
        Direction forward = forward(site);
        Direction side = side(site);
        BlockPos origin = origin(site);

        int dx = target.getX() - origin.getX();
        int dy = target.getY() - origin.getY();
        int dz = target.getZ() - origin.getZ();
        int f = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();
        int s = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();

        return origin.relative(forward, Math.max(f - 1, 0)).relative(side, s);
    }

    /**
     * Result of scanning the dig volume for the next block to clear. Distinguishing
     * {@code COMPLETE} from {@code BLOCKED_BY_UNLOADED_CHUNK} matters: the former means the tunnel
     * is genuinely finished and its claim should be released, while the latter means only that the
     * scan gave up early on an unloaded position - conflating the two would make a companion abandon
     * a claim (and the rest of the tunnel) the moment its dig reaches ground the server hasn't
     * loaded, rather than simply waiting and trying again once it has.
     */
    public enum ScanOutcome {
        FOUND,
        COMPLETE,
        BLOCKED_BY_UNLOADED_CHUNK,
        BLOCKED_BY_RECENT_FAILURE
    }

    public record ScanResult(ScanOutcome outcome, @Nullable BlockPos pos) {
        public Optional<BlockPos> position() {
            return Optional.ofNullable(this.pos);
        }
    }

    /**
     * Scans the dig volume nearest-to-farthest (by forward depth) for the next block that still
     * needs clearing. An unbreakable block (bedrock) is permanently skipped; an unloaded position
     * stops the whole scan rather than skipping ahead, since digging out of order past an unloaded
     * gap would leave a disconnected tunnel behind it - but that only pauses progress (see
     * {@link ScanOutcome}), it never counts as completion. A position the caller reports as
     * recently failed (its approach timed out, most likely - see {@code FailedTargetTracker}) is
     * skipped too, the same way an unbreakable block is: without this, a single position with an
     * awkward approach angle (edges and corners are the likely candidates, since they sit farthest
     * from the corridor's centerline) would be re-selected identically on every retry forever,
     * silently stalling every position after it in scan order rather than just that one spot.
     * <p>
     * Depth order is kept strict (it's what guarantees a fully-connected tunnel with no gaps
     * left behind), but within a single depth slice every still-uncleared cell is compared and the
     * one nearest {@code companionPos} wins, rather than always the fixed height-then-side iteration
     * order. Without this, a companion could be sent past a block it's standing right next to in
     * favor of one on the far side of the same cross-section, simply because the far one happened
     * to come first in the loop - a real, correctly-pathed route to a needlessly poorly-chosen
     * target still looks like bad routing from behind the camera.
     */
    public static ScanResult findNextUnclearedPosition(
            WorkSiteMarkerBlockEntity site, Level level, BlockPos companionPos,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        Direction forward = forward(site);
        Direction side = side(site);
        BlockPos origin = origin(site);
        int leftSpan = leftSpan(site);
        int rightSpan = rightSpan(site);

        boolean sawRecentFailure = false;
        for (int f = 0; f < site.length(); f++) {
            BlockPos nearestInSlice = null;
            double nearestDistanceSqr = Double.MAX_VALUE;
            for (int h = 0; h < site.height(); h++) {
                for (int s = -leftSpan; s <= rightSpan; s++) {
                    BlockPos pos = origin.relative(forward, f).relative(side, s).above(h);
                    if (!level.isAreaLoaded(pos, 0)) {
                        return new ScanResult(ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null);
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    if (state.getDestroySpeed(level, pos) < 0) {
                        continue;
                    }
                    if (isPermanentlyFailed.test(pos)) {
                        // Failed enough real attempts to be treated exactly like bedrock: skipped
                        // silently and permanently, never blocking completion the way a merely
                        // recently-failed position does - most likely a genuine terrain limitation
                        // (no floor to stand on out at that lateral offset) rather than bad luck.
                        continue;
                    }
                    if (isRecentlyFailed.test(pos)) {
                        // Still a real, unmined block - just skip it for now rather than getting
                        // permanently stuck retrying the identical unreachable position forever;
                        // it becomes eligible again once its failure cooldown expires. Reported as
                        // BLOCKED, not COMPLETE, even if every other position in the volume turns
                        // out to be clear, so this one is never mistaken for "nothing left to do".
                        sawRecentFailure = true;
                        continue;
                    }
                    double distanceSqr = pos.distSqr(companionPos);
                    if (nearestInSlice == null || distanceSqr < nearestDistanceSqr) {
                        nearestInSlice = pos.immutable();
                        nearestDistanceSqr = distanceSqr;
                    }
                }
            }
            if (nearestInSlice != null) {
                return new ScanResult(ScanOutcome.FOUND, nearestInSlice);
            }
        }
        return new ScanResult(sawRecentFailure ? ScanOutcome.BLOCKED_BY_RECENT_FAILURE : ScanOutcome.COMPLETE, null);
    }

    private static int leftSpan(WorkSiteMarkerBlockEntity site) {
        return site.width() / 2;
    }

    private static int rightSpan(WorkSiteMarkerBlockEntity site) {
        return site.width() - 1 - leftSpan(site);
    }
}
