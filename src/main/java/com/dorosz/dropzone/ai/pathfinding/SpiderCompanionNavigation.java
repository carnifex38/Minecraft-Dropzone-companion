package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;

public final class SpiderCompanionNavigation extends CompanionPathNavigation {
    @Nullable
    private BlockPos pathToPosition;

    public SpiderCompanionNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    public Path createPath(BlockPos target, int accuracy) {
        this.pathToPosition = target;
        return super.createPath(target, accuracy);
    }

    @Override
    public Path createPath(Entity target, int accuracy) {
        this.pathToPosition = target.blockPosition();
        return super.createPath(target, accuracy);
    }

    @Override
    public boolean moveTo(Entity target, double speedModifier) {
        Path path = this.createPath(target, 0);
        if (path != null) {
            return this.moveTo(path, speedModifier);
        }
        this.pathToPosition = target.blockPosition();
        this.speedModifier = speedModifier;
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isDone() || this.pathToPosition == null) {
            return;
        }
        boolean reachedTarget = this.pathToPosition.closerToCenterThan(this.mob.position(), this.mob.getBbWidth());
        if (reachedTarget) {
            this.pathToPosition = null;
            return;
        }
        this.mob.getMoveControl().setWantedPosition(
                this.pathToPosition.getX(), this.pathToPosition.getY(), this.pathToPosition.getZ(), this.speedModifier
        );
    }

    public boolean isDescendingTowardTarget() {
        return this.pathToPosition != null && this.mob.getY() > this.pathToPosition.getY() + 1.0D;
    }
}
