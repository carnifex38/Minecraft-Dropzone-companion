package com.dorosz.dropzone.ai;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.pathfinding.RailTracks;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.RandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionHomeWanderGoal extends WaterAvoidingRandomStrollGoal {
    private static final int STANDING_SEARCH_HEIGHT = 4;
    private static final int RETURN_ATTEMPT_INTERVAL_TICKS = 40;

    private final CompanionEntity companion;
    private long nextReturnAttemptTick;

    public CompanionHomeWanderGoal(CompanionEntity companion, double speedModifier) {
        super(companion, speedModifier);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        if (!this.isHomeIdle()) {
            return false;
        }
        long now = this.companion.level().getGameTime();
        if (now >= this.nextReturnAttemptTick && this.isOutsideHomeRadius()) {
            this.nextReturnAttemptTick = now + RETURN_ATTEMPT_INTERVAL_TICKS;
            this.trigger();
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.isHomeIdle() && super.canContinueToUse();
    }

    @Override
    public void start() {
        super.start();
        Path path = this.companion.getNavigation().getPath();
        if (path == null || !this.isWorthWalking(path)) {
            this.companion.getNavigation().stop();
        }
    }

    @Nullable
    @Override
    protected Vec3 getPosition() {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        if (homePos.isEmpty() || this.companion.getHomeDimension() == null
                || !this.companion.level().dimension().equals(this.companion.getHomeDimension())) {
            return super.getPosition();
        }
        BlockPos home = homePos.get();
        int radius = this.companion.getHomeRadius();
        RandomSource random = this.companion.getRandom();
        return RandomPos.generateRandomPos(this.companion, () -> {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = Math.sqrt(random.nextDouble()) * radius;
            int x = home.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = home.getZ() + (int) Math.round(Math.sin(angle) * distance);
            return this.findStandingSpot(x, home.getY(), z);
        });
    }

    private boolean isHomeIdle() {
        return this.companion.getMode() == CompanionMode.HOME && !this.companion.isWorkJobRunning();
    }

    private boolean isOutsideHomeRadius() {
        return this.companion.hasRestriction() && !this.companion.isWithinRestriction();
    }

    @Nullable
    private BlockPos findStandingSpot(int x, int homeY, int z) {
        for (int offset = 0; offset <= STANDING_SEARCH_HEIGHT; offset++) {
            BlockPos higher = new BlockPos(x, homeY + offset, z);
            if (this.canStandAt(higher)) {
                return higher;
            }
            if (offset > 0) {
                BlockPos lower = new BlockPos(x, homeY - offset, z);
                if (this.canStandAt(lower)) {
                    return lower;
                }
            }
        }
        return null;
    }

    private boolean canStandAt(BlockPos spot) {
        Level level = this.companion.level();
        return this.companion.isWithinRestriction(spot)
                && !RailTracks.isTrack(level, spot)
                && !level.getBlockState(spot).blocksMotion()
                && level.getFluidState(spot).isEmpty()
                && !level.getBlockState(spot.above()).blocksMotion()
                && level.getBlockState(spot.below()).blocksMotion();
    }

    private boolean isWorthWalking(Path path) {
        if (path.canReach()) {
            return true;
        }
        if (!this.isOutsideHomeRadius()) {
            return false;
        }
        Node end = path.getEndNode();
        BlockPos center = this.companion.getRestrictCenter();
        return end != null && center.distSqr(end.asBlockPos()) < center.distSqr(this.companion.blockPosition());
    }
}
