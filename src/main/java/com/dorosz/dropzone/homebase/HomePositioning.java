package com.dorosz.dropzone.homebase;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HomePositioning {

    private static final int MAX_UPWARD_SEARCH = 16;

    private HomePositioning() {}

    public static Optional<BlockPos> resolveSafeStandingPos(Level level, CompanionEntity companion, BlockPos pos) {
        BlockPos candidate = pos;
        for (int i = 0; i <= MAX_UPWARD_SEARCH; i++) {
            if (isSafeStandingPos(level, companion, candidate)) {
                return Optional.of(candidate.immutable());
            }
            candidate = candidate.above();
        }
        return Optional.empty();
    }

    private static boolean isSafeStandingPos(Level level, CompanionEntity companion, BlockPos candidate) {
        BlockPos floorPos = candidate.below();
        if (!level.isInWorldBounds(candidate)
                || !level.isInWorldBounds(floorPos)
                || !level.isAreaLoaded(candidate, 0)
                || !level.getBlockState(floorPos).entityCanStandOn(level, floorPos, companion)) {
            return false;
        }

        Vec3 center = Vec3.atBottomCenterOf(candidate);
        AABB bounds = companion.getDimensions(Pose.STANDING).makeBoundingBox(center);
        BlockPos upperCorner = BlockPos.containing(bounds.maxX - 1.0E-7D, bounds.maxY - 1.0E-7D, bounds.maxZ - 1.0E-7D);
        if (!level.isInWorldBounds(upperCorner)
                || !level.getWorldBorder().isWithinBounds(bounds)
                || !level.noCollision(companion, bounds)
                || level.containsAnyLiquid(bounds)) {
            return false;
        }
        return true;
    }
}
