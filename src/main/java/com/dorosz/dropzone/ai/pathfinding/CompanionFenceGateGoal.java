package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.GoalUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

public class CompanionFenceGateGoal extends Goal {
    private static final double REACH_DISTANCE_SQR = 2.25D;
    private static final int FORGET_TIME_TICKS = 20;

    private final Mob mob;
    private BlockPos gatePos = BlockPos.ZERO;
    private boolean hasGate;
    private boolean passed;
    private float openDirX;
    private float openDirZ;
    private int forgetTime;

    public CompanionFenceGateGoal(Mob mob) {
        this.mob = mob;
        if (!GoalUtils.hasGroundPathNavigation(mob)) {
            throw new IllegalArgumentException("Unsupported mob type for CompanionFenceGateGoal");
        }
    }

    @Override
    public boolean canUse() {
        if (!this.mob.horizontalCollision) {
            return false;
        }
        GroundPathNavigation navigation = (GroundPathNavigation) this.mob.getNavigation();
        Path path = navigation.getPath();
        if (path == null || path.isDone() || !navigation.canOpenDoors()) {
            return false;
        }
        for (int i = 0; i < Math.min(path.getNextNodeIndex() + 2, path.getNodeCount()); i++) {
            Node node = path.getNode(i);
            BlockPos candidate = new BlockPos(node.x, node.y, node.z);
            if (this.mob.distanceToSqr(candidate.getX() + 0.5D, this.mob.getY(), candidate.getZ() + 0.5D) <= REACH_DISTANCE_SQR
                    && isClosedFenceGate(candidate)) {
                this.gatePos = candidate;
                this.hasGate = true;
                return true;
            }
        }
        BlockPos underfoot = this.mob.blockPosition();
        if (isClosedFenceGate(underfoot)) {
            this.gatePos = underfoot;
            this.hasGate = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.forgetTime > 0 && !this.passed;
    }

    @Override
    public void start() {
        this.passed = false;
        this.forgetTime = FORGET_TIME_TICKS;
        this.openDirX = (float) (this.gatePos.getX() + 0.5D - this.mob.getX());
        this.openDirZ = (float) (this.gatePos.getZ() + 0.5D - this.mob.getZ());
        setOpen(true);
    }

    @Override
    public void stop() {
        setOpen(false);
        this.hasGate = false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        this.forgetTime--;
        float dx = (float) (this.gatePos.getX() + 0.5D - this.mob.getX());
        float dz = (float) (this.gatePos.getZ() + 0.5D - this.mob.getZ());
        if (this.openDirX * dx + this.openDirZ * dz < 0.0F) {
            this.passed = true;
        }
    }

    private boolean isClosedFenceGate(BlockPos pos) {
        BlockState state = this.mob.level().getBlockState(pos);
        return state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
    }

    private void setOpen(boolean open) {
        if (!this.hasGate) {
            return;
        }
        Level level = this.mob.level();
        BlockState state = level.getBlockState(this.gatePos);
        if (!(state.getBlock() instanceof FenceGateBlock gate) || state.getValue(FenceGateBlock.OPEN) == open) {
            return;
        }
        level.setBlock(this.gatePos, state.setValue(FenceGateBlock.OPEN, open), 10);
        level.playSound(
                null, this.gatePos, open ? gate.openSound : gate.closeSound,
                SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F
        );
        level.gameEvent(this.mob, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, this.gatePos);
    }
}
