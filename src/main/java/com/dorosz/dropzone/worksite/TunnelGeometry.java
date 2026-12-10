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

        public boolean contains(BlockPos pos) {
            return pos.getX() >= this.min.getX() && pos.getX() <= this.max.getX()
                    && pos.getY() >= this.min.getY() && pos.getY() <= this.max.getY()
                    && pos.getZ() >= this.min.getZ() && pos.getZ() <= this.max.getZ();
        }

        public boolean contains(Bounds other) {
            return this.contains(other.min) && this.contains(other.max);
        }

        public Bounds expandedBy(int horizontal, int below, int above) {
            return new Bounds(
                    this.min.offset(-horizontal, -below, -horizontal),
                    this.max.offset(horizontal, above, horizontal)
            );
        }

        public Bounds enclosing(Bounds other) {
            return new Bounds(
                    new BlockPos(
                            Math.min(this.min.getX(), other.min.getX()),
                            Math.min(this.min.getY(), other.min.getY()),
                            Math.min(this.min.getZ(), other.min.getZ())
                    ),
                    new BlockPos(
                            Math.max(this.max.getX(), other.max.getX()),
                            Math.max(this.max.getY(), other.max.getY()),
                            Math.max(this.max.getZ(), other.max.getZ())
                    )
            );
        }
    }

    public static Direction forward(WorkSiteMarkerBlockEntity site) {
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

        return Bounds.of(corner1, corner2);
    }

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
        boolean sawPermanentFailure = false;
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
                        sawPermanentFailure = true;
                        continue;
                    }
                    if (isRecentlyFailed.test(pos)) {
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
        return new ScanResult(
                sawRecentFailure || sawPermanentFailure ? ScanOutcome.BLOCKED_BY_RECENT_FAILURE : ScanOutcome.COMPLETE, null
        );
    }

    private static int leftSpan(WorkSiteMarkerBlockEntity site) {
        return site.width() / 2;
    }

    private static int rightSpan(WorkSiteMarkerBlockEntity site) {
        return site.width() - 1 - leftSpan(site);
    }
}
