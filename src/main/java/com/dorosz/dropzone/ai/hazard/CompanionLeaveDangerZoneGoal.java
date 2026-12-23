package com.dorosz.dropzone.ai.hazard;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

public class CompanionLeaveDangerZoneGoal extends Goal {
    public static final double LEAVING_SPEED = 1.2D;
    public static final double STOPS_THIS_FAR_OUTSIDE = 2.5D;
    public static final int WAITS_AFTER_FINDING_NO_WAY_OUT_TICKS = 20;
    private static final double[] BEARINGS_TRIED_DEGREES = {0.0D, 30.0D, -30.0D, 60.0D, -60.0D, 90.0D, -90.0D, 135.0D, -135.0D, 180.0D};
    private static final int[] HEIGHTS_TRIED = {0, 1, -1, 2, -2, 3, -3};
    private static final int ROUTES_PLANNED_PER_LOOK = 3;

    private final CompanionEntity companion;
    @Nullable
    private Path wayOut;
    private long looksAgainAtTick = Long.MIN_VALUE;
    private long timesLeft;

    public CompanionLeaveDangerZoneGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public long timesLeft() {
        return this.timesLeft;
    }

    @Override
    public boolean canUse() {
        if (this.companion.isPassenger() || this.companion.isSleeping() || this.companion.isAwayRecovering()) {
            return false;
        }
        long now = this.companion.level().getGameTime();
        if (now < this.looksAgainAtTick) {
            return false;
        }
        Optional<DangerZone> zone = DangerZones.around(this.companion);
        if (zone.isEmpty()) {
            return false;
        }
        this.wayOut = this.planWayOutOf(zone.get());
        if (this.wayOut == null) {
            this.looksAgainAtTick = now + WAITS_AFTER_FINDING_NO_WAY_OUT_TICKS;
            return false;
        }
        return true;
    }

    @Override
    public void start() {
        this.timesLeft++;
        this.companion.getNavigation().moveTo(this.wayOut, LEAVING_SPEED);
        this.wayOut = null;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.companion.getNavigation().isDone();
    }

    @Override
    public void stop() {
        this.wayOut = null;
        this.companion.getNavigation().stop();
    }

    @Nullable
    private Path planWayOutOf(DangerZone zone) {
        Level level = this.companion.level();
        double bearing = Math.atan2(this.companion.getZ() - zone.z(), this.companion.getX() - zone.x());
        double distance = zone.radius() + STOPS_THIS_FAR_OUTSIDE;
        int planned = 0;
        for (double offset : BEARINGS_TRIED_DEGREES) {
            double radians = bearing + Math.toRadians(offset);
            BlockPos column = BlockPos.containing(
                    zone.x() + Math.cos(radians) * distance, this.companion.getY(), zone.z() + Math.sin(radians) * distance);
            BlockPos standing = this.standingCellIn(level, column);
            if (standing == null) {
                continue;
            }
            Path path = this.companion.getNavigation().createPath(standing, 0);
            if (path != null && endsClearOfZones(level, path)) {
                return path;
            }
            if (++planned >= ROUTES_PLANNED_PER_LOOK) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private BlockPos standingCellIn(Level level, BlockPos column) {
        for (int rise : HEIGHTS_TRIED) {
            BlockPos cell = column.above(rise);
            if (level.isLoaded(cell)
                    && WalkNodeEvaluator.getPathTypeStatic(this.companion, cell) == PathType.WALKABLE
                    && !DangerZones.reachesCell(level, cell)) {
                return cell;
            }
        }
        return null;
    }

    private static boolean endsClearOfZones(Level level, Path path) {
        Node end = path.getEndNode();
        return end != null && path.getNodeCount() > 1 && !DangerZones.reachesCell(level, end.asBlockPos());
    }
}
