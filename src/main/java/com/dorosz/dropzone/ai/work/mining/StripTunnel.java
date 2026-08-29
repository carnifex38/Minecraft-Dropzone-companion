package com.dorosz.dropzone.ai.work.mining;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.attachment.WorkSiteMarkerData.MiningRules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;

public final class StripTunnel {
    private StripTunnel() {}

    public static Direction readSignFacing(BlockState signState) {
        if (signState.hasProperty(WallSignBlock.FACING)) {
            return signState.getValue(WallSignBlock.FACING);
        }
        if (signState.hasProperty(StandingSignBlock.ROTATION)) {
            int rotation = signState.getValue(StandingSignBlock.ROTATION);
            return Direction.fromYRot(RotationSegment.convertToDegrees(rotation));
        }
        return Direction.NORTH;
    }

    public static Direction excavationFacing(BlockState signState, MiningRules rules) {
        Direction facing = readSignFacing(signState);
        return rules.invertDirection() ? facing.getOpposite() : facing;
    }

    public static List<BlockPos> markerFootprint(BlockPos markerPos, BlockState signState) {
        List<BlockPos> cells = new ArrayList<>();
        cells.add(markerPos);
        if (signState.hasProperty(WallSignBlock.FACING)) {
            cells.add(markerPos.relative(signState.getValue(WallSignBlock.FACING).getOpposite(), 1));
        } else {
            cells.add(markerPos.below());
        }
        return cells;
    }

    public static List<BlockPos> crossSection(BlockPos origin, Direction facing, MiningRules rules, int advanced) {
        List<BlockPos> cells = new ArrayList<>();
        Direction perpendicular = facing.getClockWise();
        BlockPos rowOrigin = origin.relative(facing, advanced);

        int height = Math.max(1, rules.boreHeight());
        int leftSpan = leftSpan(rules.boreWidth());
        int rightSpan = rightSpan(rules.boreWidth());

        for (int levelUp = 0; levelUp < height; levelUp++) {
            for (int across = -leftSpan; across <= rightSpan; across++) {
                cells.add(rowOrigin.relative(perpendicular, across).above(levelUp));
            }
        }
        return cells;
    }

    public static int leftSpan(int boreWidth) {
        return Math.max(1, boreWidth) / 2;
    }

    public static int rightSpan(int boreWidth) {
        int width = Math.max(1, boreWidth);
        return width - 1 - leftSpan(width);
    }

    public static BlockPos floorOf(BlockPos origin, Direction facing, int advanced) {
        return origin.relative(facing, advanced);
    }

    public static boolean isExhausted(MiningRules rules, int advanced) {
        return advanced >= Math.max(1, rules.maxDistance());
    }
}
