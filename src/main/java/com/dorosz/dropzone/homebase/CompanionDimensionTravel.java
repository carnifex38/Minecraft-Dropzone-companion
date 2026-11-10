package com.dorosz.dropzone.homebase;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

public final class CompanionDimensionTravel {
    private CompanionDimensionTravel() {}

    @Nullable
    public static CompanionEntity travelTo(CompanionEntity companion, ServerLevel destinationLevel, BlockPos nearPos) {
        Optional<BlockPos> safePos = HomePositioning.resolveSafeStandingPos(destinationLevel, companion, nearPos);
        if (safePos.isEmpty()) {
            return null;
        }
        BlockPos pos = safePos.get();

        if (companion.isSleeping()) {
            companion.stopSleeping();
        }

        if (companion.level().dimension().equals(destinationLevel.dimension())) {
            companion.teleportTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            return companion;
        }

        DimensionTransition transition = new DimensionTransition(
                destinationLevel,
                Vec3.atBottomCenterOf(pos),
                Vec3.ZERO,
                companion.getYRot(),
                companion.getXRot(),
                DimensionTransition.DO_NOTHING
        );
        Entity arrived = companion.changeDimension(transition);
        return arrived instanceof CompanionEntity companionArrived ? companionArrived : null;
    }
}
