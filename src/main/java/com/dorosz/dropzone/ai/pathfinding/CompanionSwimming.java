package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class CompanionSwimming {
    private CompanionSwimming() {}

    public static final double SUBMERGED_BLOCKS_PER_TICK = 0.14D;
    public static final double SURFACE_BLOCKS_PER_TICK = 0.11D;
    public static final double BREATH_SHARE_SPENT_ON_ONE_DIVE = 0.6D;
    public static final float BREATH_SHARE_KEPT_FOR_THE_WAY_BACK = 0.5F;
    public static final float SUBMERGED_EXTRA_COST = 4.0F;
    public static final float UNLIMITED_BREATH = Float.MAX_VALUE;
    public static final int AIR_TICKS_THAT_SEND_A_COMPANION_UP = 100;
    public static final int AIR_TICKS_THAT_END_THE_BREATHER = 240;
    public static final int BREATHING_SPOT_SEARCH_CELLS = 512;

    public static boolean isWater(BlockGetter level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    public static boolean isSubmergedCell(BlockGetter level, BlockPos pos) {
        return isWater(level, pos) && isWater(level, pos.above());
    }

    public static boolean isHazardousWater(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.BUBBLE_COLUMN) || level.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK);
    }

    public static boolean isBreathingSpot(BlockGetter level, BlockPos pos) {
        BlockPos above = pos.above();
        return isWater(level, pos) && !isWater(level, above) && level.getBlockState(above).getCollisionShape(level, above).isEmpty();
    }

    public static boolean isSwimmable(BlockGetter level, BlockPos pos) {
        if (!isWater(level, pos) || isHazardousWater(level, pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        BlockPos above = pos.above();
        return level.getBlockState(above).getCollisionShape(level, above).isEmpty() && !level.getBlockState(above).is(Blocks.BUBBLE_COLUMN);
    }

    public static Vec3 strokeToward(double xDif, double yDif, double zDif, double blocksPerTick) {
        double horizontal = Math.sqrt(xDif * xDif + zDif * zDif);
        double vertical = Math.max(-blocksPerTick, Math.min(yDif, blocksPerTick));
        double along = Math.min(horizontal, Math.sqrt(blocksPerTick * blocksPerTick - vertical * vertical));
        double scale = horizontal > 1.0E-6D ? along / horizontal : 0.0D;
        return new Vec3(xDif * scale, vertical, zDif * scale);
    }

    public static float blocksOnOneBreath(int airSupplyTicks, boolean breathesWater) {
        if (breathesWater) {
            return UNLIMITED_BREATH;
        }
        return (float) (Math.max(0, airSupplyTicks) * SUBMERGED_BLOCKS_PER_TICK * BREATH_SHARE_SPENT_ON_ONE_DIVE);
    }
}
