package com.dorosz.dropzone.ai.pathfinding;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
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
        if (!isClimbUpward(index)) {
            return centered;
        }

        Node node = this.getNode(index);
        BlockPos pos = new BlockPos(node.x, node.y, node.z);
        BlockState state = entity.level().getBlockState(pos);
        Direction wall = climbWallDirection(entity.level(), pos, state);
        if (wall == null) {
            return centered;
        }
        return centered.add(wall.getStepX() * CLIMB_WALL_BIAS, 0.0D, wall.getStepZ() * CLIMB_WALL_BIAS);
    }

    private boolean isClimbUpward(int index) {
        if (index <= 0) {
            return false;
        }
        Node previous = this.getNode(index - 1);
        Node current = this.getNode(index);
        return previous.x == current.x && previous.z == current.z && current.y - previous.y == 1;
    }

    @Nullable
    private static Direction climbWallDirection(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof LadderBlock) {
            return state.getValue(LadderBlock.FACING).getOpposite();
        }
        if (state.getBlock() instanceof VineBlock) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (state.getValue(VineBlock.getPropertyForFace(side)) && isWallBehind(level, pos, side)) {
                    return side;
                }
            }
        }
        return null;
    }

    private static boolean isWallBehind(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos behind = pos.relative(side);
        return Block.isFaceFull(level.getBlockState(behind).getCollisionShape(level, behind), side.getOpposite());
    }
}
