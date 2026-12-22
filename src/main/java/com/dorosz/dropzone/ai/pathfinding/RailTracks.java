package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;

public final class RailTracks {
    private RailTracks() {}

    public static final float COST_OF_A_STEP_ON_A_TRACK = 4.0F;

    public static boolean isTrack(BlockGetter level, BlockPos cell) {
        return level.getBlockState(cell).is(BlockTags.RAILS);
    }
}
