package com.dorosz.dropzone.ai.work.mining;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.attachment.WorkSiteMarkerData.MiningRules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class StripTunnel {
    private StripTunnel() {}

    public static List<BlockPos> crossSection(BlockPos origin, Direction facing, MiningRules rules, int advanced) {
        List<BlockPos> cells = new ArrayList<>();
        Direction perpendicular = facing.getClockWise();
        BlockPos rowOrigin = origin.relative(facing, advanced);

        int width = Math.max(1, rules.boreWidth());
        int height = Math.max(1, rules.boreHeight());
        int leftSpan = width / 2;
        int rightSpan = width - 1 - leftSpan;

        for (int levelUp = 0; levelUp < height; levelUp++) {
            for (int across = -leftSpan; across <= rightSpan; across++) {
                cells.add(rowOrigin.relative(perpendicular, across).above(levelUp));
            }
        }
        return cells;
    }

    public static BlockPos floorOf(BlockPos origin, Direction facing, int advanced) {
        return origin.relative(facing, advanced);
    }

    public static boolean isExhausted(MiningRules rules, int advanced) {
        return advanced >= Math.max(1, rules.maxDistance());
    }
}
