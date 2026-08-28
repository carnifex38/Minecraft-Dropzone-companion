package com.dorosz.dropzone.homebase;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class HomePositioning {

    private static final int MAX_UPWARD_SEARCH = 16;

    private HomePositioning() {}

    public static BlockPos resolveSafeStandingPos(Level level, BlockPos pos) {
        BlockPos candidate = pos;
        for (int i = 0; i < MAX_UPWARD_SEARCH; i++) {
            BlockState state = level.getBlockState(candidate);
            if (state.getCollisionShape(level, candidate).isEmpty() && state.getFluidState().isEmpty()) {
                return candidate;
            }
            candidate = candidate.above();
        }
        return pos;
    }
}
