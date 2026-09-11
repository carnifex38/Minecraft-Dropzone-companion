package com.dorosz.dropzone.ai.formation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class OwnerTrail {
    public static final int CAPACITY = 24;
    static final int HEADING_SPAN = 3;
    static final int MOVING_GRACE_TICKS = 20;
    private static final double MIN_MOVE_DISTANCE_SQR = 0.01D;
    private static final double MAX_STEP_DISTANCE_SQR = 64.0D;

    private final ArrayDeque<BlockPos> crumbs = new ArrayDeque<>();
    private int airborneTicks;
    private Vec3 lastPosition;
    private long lastMoveTick = Long.MIN_VALUE;

    public void record(Entity owner) {
        long tick = owner.level().getGameTime();
        Vec3 position = owner.position();
        if (this.lastPosition == null || position.distanceToSqr(this.lastPosition) > MIN_MOVE_DISTANCE_SQR) {
            this.lastPosition = position;
            this.lastMoveTick = tick;
        }
        if (!owner.onGround()) {
            this.airborneTicks++;
            return;
        }
        this.airborneTicks = 0;
        this.record(owner.blockPosition());
    }

    private void record(BlockPos pos) {
        BlockPos last = this.crumbs.peekLast();
        if (last != null && last.equals(pos)) {
            return;
        }
        if (last != null && last.distSqr(pos) > MAX_STEP_DISTANCE_SQR) {
            this.crumbs.clear();
        }
        BlockPos previous = this.crumbAt(1);
        if (previous != null && previous.equals(pos)) {
            this.crumbs.pollLast();
            return;
        }
        this.crumbs.addLast(pos.immutable());
        while (this.crumbs.size() > CAPACITY) {
            this.crumbs.pollFirst();
        }
    }

    public boolean isMoving(long tick) {
        return this.lastMoveTick != Long.MIN_VALUE && tick - this.lastMoveTick <= MOVING_GRACE_TICKS;
    }

    public int airborneTicks() {
        return this.airborneTicks;
    }

    public Optional<BlockPos> anchor() {
        return Optional.ofNullable(this.crumbs.peekLast());
    }

    public Optional<FormationGeometry.Heading> heading() {
        if (this.crumbs.size() < 2) {
            return Optional.empty();
        }
        BlockPos last = this.crumbs.peekLast();
        BlockPos from = this.crumbAt(Math.min(HEADING_SPAN, this.crumbs.size() - 1));
        return FormationGeometry.Heading.fromVector(last.getX() - from.getX(), last.getZ() - from.getZ());
    }

    public List<BlockPos> crumbsBehind(int count) {
        List<BlockPos> behind = new ArrayList<>();
        Iterator<BlockPos> iterator = this.crumbs.descendingIterator();
        if (iterator.hasNext()) {
            iterator.next();
        }
        while (iterator.hasNext() && behind.size() < count) {
            behind.add(iterator.next());
        }
        return behind;
    }

    private BlockPos crumbAt(int stepsBack) {
        if (stepsBack >= this.crumbs.size()) {
            return null;
        }
        Iterator<BlockPos> iterator = this.crumbs.descendingIterator();
        BlockPos crumb = iterator.next();
        for (int i = 0; i < stepsBack; i++) {
            crumb = iterator.next();
        }
        return crumb;
    }
}
