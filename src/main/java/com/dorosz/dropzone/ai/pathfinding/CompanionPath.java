package com.dorosz.dropzone.ai.pathfinding;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionPath extends Path {

    private static final double CLIMB_WALL_BIAS = 0.35D;

    public CompanionPath(List<Node> nodes, BlockPos target, boolean reached) {
        super(nodes, target, reached);
    }

    @Override
    public Vec3 getEntityPosAtNode(Entity entity, int index) {
        Vec3 centered = super.getEntityPosAtNode(entity, index);
        if (!isClimbContinuation(index)) {
            return centered;
        }

        Node node = this.getNode(index);
        BlockPos pos = new BlockPos(node.x, node.y, node.z);
        BlockState state = entity.level().getBlockState(pos);
        Direction wall = climbWallDirection(state);
        if (wall == null) {
            return centered;
        }
        return centered.add(wall.getStepX() * CLIMB_WALL_BIAS, 0.0D, wall.getStepZ() * CLIMB_WALL_BIAS);
    }

    private boolean isClimbContinuation(int index) {
        if (index <= 0) {
            return false;
        }
        Node previous = this.getNode(index - 1);
        Node current = this.getNode(index);
        return previous.x == current.x && previous.z == current.z && Math.abs(previous.y - current.y) == 1;
    }

    @Nullable
    private static Direction climbWallDirection(BlockState state) {
        if (state.getBlock() instanceof LadderBlock) {
            return state.getValue(LadderBlock.FACING).getOpposite();
        }
        if (state.getBlock() instanceof VineBlock) {
            if (state.getValue(VineBlock.NORTH)) {
                return Direction.NORTH;
            }
            if (state.getValue(VineBlock.SOUTH)) {
                return Direction.SOUTH;
            }
            if (state.getValue(VineBlock.EAST)) {
                return Direction.EAST;
            }
            if (state.getValue(VineBlock.WEST)) {
                return Direction.WEST;
            }
        }
        return null;
    }
}
