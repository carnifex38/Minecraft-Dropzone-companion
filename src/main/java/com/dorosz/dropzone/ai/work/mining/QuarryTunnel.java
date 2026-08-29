package com.dorosz.dropzone.ai.work.mining;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.attachment.WorkSiteMarkerData.MiningRules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class QuarryTunnel {
    private QuarryTunnel() {}

    public static List<BlockPos> layerRow(BlockPos origin, Direction facing, MiningRules rules, int depthLevel, int advanced) {
        List<BlockPos> cells = new ArrayList<>();
        Direction perpendicular = facing.getClockWise();
        BlockPos rowOrigin = origin.below(depthLevel).relative(facing, advanced);
        int leftSpan = StripTunnel.leftSpan(rules.boreWidth());
        int rightSpan = StripTunnel.rightSpan(rules.boreWidth());

        for (int across = -leftSpan; across <= rightSpan; across++) {
            cells.add(rowOrigin.relative(perpendicular, across));
        }
        return cells;
    }

    public static BlockPos layerFloorOf(BlockPos origin, Direction facing, int depthLevel, int advanced) {
        return origin.below(depthLevel).relative(facing, advanced);
    }

    // Sits beside the entrance rather than at the far end of the pit, so the walk to the shaft stays short no
    // matter how long the quarry is - one row back toward the marker, then clearance sideways, mirroring how
    // BranchTunnel.shaftCenter sits beside (never inside) the trunk it serves. The +2 (not +1) matches
    // BranchTunnel.shaftCenter's own clearance (branchClearance(...) + 1, i.e. span + 2): the ring extends 1
    // cell beyond its own center in every direction, so a lone +1 still lets the ring's near edge reach back
    // far enough to overlap - and destroy - the marker sign itself. One level below origin's own Y, so shaft
    // level 0 (BranchTunnel.ringPositions/descentStep with levelDown = 0) lines up with the transition from
    // layer 0 down to layer 1, rather than sitting at layer 0's own Y - every layer here is exactly 1 block
    // tall, so "shaft level d" and "layer d to layer d+1" always mean the same thing with no offset.
    public static BlockPos shaftCenter(BlockPos origin, Direction facing, MiningRules rules) {
        int clearance = StripTunnel.rightSpan(rules.boreWidth()) + 2;
        return origin.below(1).relative(facing.getOpposite(), 1).relative(facing.getClockWise(), clearance);
    }
}
