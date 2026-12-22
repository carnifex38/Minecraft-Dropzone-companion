package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.profiling.AiProfiler;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

public final class StraightWalk {
    public static final double REACH = 24.0D;
    public static final double FARTHEST_GROUND_IT_JUDGES = REACH + 2.0D;
    static final String LOOK_AHEAD_BUCKET = AiProfiler.SCAN_PREFIX + "StraightWalk.lookAhead";
    private static final double REACH_SQR = REACH * REACH;
    private static final int NO_INDEX = -1;
    private static final long NO_CELL = Long.MIN_VALUE;

    enum Outcome {
        ROUTE_STANDS,
        ROUTE_IS_LOST
    }

    private final Mob mob;
    private final ClearGround clearGround;
    @Nullable
    private Path route;
    private long lookedFromCell = NO_CELL;
    private int lookedAtIndex = NO_INDEX;
    private int aimIndex = NO_INDEX;
    private int firstSkippedIndex = NO_INDEX;

    StraightWalk(Mob mob) {
        this.mob = mob;
        this.clearGround = new ClearGround(mob);
    }

    boolean isWalkingALane(Path path) {
        return path == this.route && this.aimIndex != NO_INDEX && this.aimIndex == path.getNextNodeIndex();
    }

    int indexTheLaneBeganAt() {
        return this.firstSkippedIndex;
    }

    void groundChanged() {
        this.clearGround.forget();
    }

    Outcome aimAlong(Path path) {
        if (path != this.route) {
            this.route = path;
            this.forgetTheLane();
        }
        int next = path.getNextNodeIndex();
        if (next != this.aimIndex) {
            this.aimIndex = NO_INDEX;
            this.firstSkippedIndex = NO_INDEX;
        }
        if (!DebugSettings.isStraightWalkEnabled() || !this.mob.onGround()) {
            return Outcome.ROUTE_STANDS;
        }
        boolean walkingALane = this.aimIndex != NO_INDEX;
        long cell = this.mob.blockPosition().asLong();
        if (cell == this.lookedFromCell && next == this.lookedAtIndex) {
            return Outcome.ROUTE_STANDS;
        }
        this.lookedFromCell = cell;
        long started = AiProfiler.start();
        this.clearGround.startLooking(this.mob.level().getGameTime());
        try {
            return this.lookAhead(path, next, walkingALane);
        } finally {
            this.clearGround.stopLooking();
            AiProfiler.record(LOOK_AHEAD_BUCKET, started);
        }
    }

    private Outcome lookAhead(Path path, int next, boolean walkingALane) {
        int farthest = this.farthestInALane(path, next, this.lastOfThePlainStretch(path, next));
        if (farthest != NO_INDEX) {
            if (farthest > next) {
                if (!walkingALane) {
                    this.firstSkippedIndex = next;
                }
                path.setNextNodeIndex(farthest);
                this.aimIndex = farthest;
            }
            this.lookedAtIndex = farthest;
            return Outcome.ROUTE_STANDS;
        }
        this.lookedAtIndex = next;
        if (!walkingALane || this.itsBodyKeepsToClearGroundAsFarAs(path.getNode(next))) {
            return Outcome.ROUTE_STANDS;
        }
        int rejoin = this.farthestInALane(path, this.firstSkippedIndex, next - 1);
        if (rejoin == NO_INDEX) {
            this.forgetTheLane();
            return Outcome.ROUTE_IS_LOST;
        }
        path.setNextNodeIndex(rejoin);
        this.aimIndex = rejoin;
        this.lookedAtIndex = rejoin;
        return Outcome.ROUTE_STANDS;
    }

    private void forgetTheLane() {
        this.aimIndex = NO_INDEX;
        this.firstSkippedIndex = NO_INDEX;
        this.lookedAtIndex = NO_INDEX;
        this.lookedFromCell = NO_CELL;
    }

    private int lastOfThePlainStretch(Path path, int first) {
        if (first > 0 && !isOneStepOnALevel(path.getNode(first - 1), path.getNode(first))) {
            return NO_INDEX;
        }
        int last = NO_INDEX;
        for (int index = first; index < path.getNodeCount(); index++) {
            Node node = path.getNode(index);
            if (!isPlain(node) || index > first && !isOneStepOnALevel(path.getNode(index - 1), node)) {
                return last > first ? last - 1 : NO_INDEX;
            }
            if (this.horizontalDistanceSqrTo(node) > REACH_SQR) {
                break;
            }
            last = index;
        }
        return last;
    }

    private int farthestInALane(Path path, int first, int last) {
        if (last == NO_INDEX || last < first) {
            return NO_INDEX;
        }
        Vec3 spot = this.mob.position();
        int level = path.getNode(first).y;
        for (int index = last; index >= first; index--) {
            Node node = path.getNode(index);
            if (StraightLane.everyColumnPasses(spot.x, spot.z, node.x + 0.5D, node.z + 0.5D,
                    (x, z) -> this.clearGround.isClear(x, level, z))) {
                return index;
            }
        }
        return NO_INDEX;
    }

    private boolean itsBodyKeepsToClearGroundAsFarAs(Node aim) {
        Vec3 spot = this.mob.position();
        return StraightLane.everyColumnPasses(spot.x, spot.z, aim.x + 0.5D, aim.z + 0.5D, this.mob.getBbWidth() * 0.5D,
                (x, z) -> this.clearGround.isClear(x, aim.y, z));
    }

    private double horizontalDistanceSqrTo(Node node) {
        double xDif = node.x + 0.5D - this.mob.getX();
        double zDif = node.z + 0.5D - this.mob.getZ();
        return xDif * xDif + zDif * zDif;
    }

    private static boolean isPlain(Node node) {
        return node.type == PathType.WALKABLE && node.costMalus == 0.0F;
    }

    private static boolean isOneStepOnALevel(Node from, Node to) {
        return from.y == to.y && Math.abs(to.x - from.x) <= 1 && Math.abs(to.z - from.z) <= 1;
    }
}
