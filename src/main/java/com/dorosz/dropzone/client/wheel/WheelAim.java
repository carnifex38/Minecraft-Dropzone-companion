package com.dorosz.dropzone.client.wheel;

import com.dorosz.dropzone.ai.mining.OreBlocks;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.PartyOrders;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class WheelAim {
    private static final double AIM_RANGE_BLOCKS = PartyOrders.MAX_AIM_DISTANCE;
    private static final double MINE_RANGE_SQR = PartyOrders.MAX_MINE_DISTANCE * PartyOrders.MAX_MINE_DISTANCE;
    private static final double SWEEP_MARGIN = 1.0D;

    private WheelAim() {
    }

    static WheelCrosshair sample(Minecraft minecraft) {
        Player player = minecraft.player;
        Level level = minecraft.level;
        if (player == null || level == null) {
            return WheelCrosshair.NOTHING;
        }
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 reachEnd = eye.add(player.getViewVector(1.0F).scale(AIM_RANGE_BLOCKS));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, reachEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        boolean aimsAtBlock = blockHit.getType() == HitResult.Type.BLOCK;
        double blockDistanceSqr = aimsAtBlock ? eye.distanceToSqr(blockHit.getLocation()) : AIM_RANGE_BLOCKS * AIM_RANGE_BLOCKS;

        AABB sweep = player.getBoundingBox().expandTowards(reachEnd.subtract(eye)).inflate(SWEEP_MARGIN);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, eye, reachEnd, sweep, entity -> isOrderable(entity, player), blockDistanceSqr);
        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity living) {
            return WheelCrosshair.creature(living.getDisplayName(), living.getId(), living.blockPosition());
        }
        if (aimsAtBlock) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                boolean closeEnoughToMine = blockDistanceSqr <= MINE_RANGE_SQR;
                BlockPos orePos = closeEnoughToMine && OreBlocks.isOre(state) ? pos : null;
                return WheelCrosshair.block(state.getBlock().getName(), orePos, pos.relative(blockHit.getDirection()));
            }
        }
        return WheelCrosshair.NOTHING;
    }

    private static boolean isOrderable(Entity entity, Player player) {
        return entity instanceof LivingEntity living
                && living.isAlive()
                && !living.isSpectator()
                && living.isPickable()
                && !(living instanceof CompanionEntity companion && companion.isOwnedBy(player));
    }
}
