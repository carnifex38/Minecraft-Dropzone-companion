package com.dorosz.dropzone.ai.work;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;

public final class WorldSafety {
    private WorldSafety() {}

    public static boolean isWithinHomeSafeZone(CompanionEntity companion, BlockPos pos) {
        return companion.getHomePos()
                .map(homePos -> homePos.distSqr(pos) <= (double) companion.getHomeRadius() * companion.getHomeRadius())
                .orElse(false);
    }
}
