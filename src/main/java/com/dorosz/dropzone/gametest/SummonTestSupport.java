package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class SummonTestSupport {
    private SummonTestSupport() {}

    private static final int FLOOR_EDGE = 15;
    private static final int FAR_PLATFORM_Y = 200;

    @SuppressWarnings("removal")
    static ServerPlayer ownerAt(GameTestHelper helper, int x, int z) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(x, 2, z));
        owner.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        owner.setOnGround(true);
        return owner;
    }

    static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= FLOOR_EDGE; x++) {
            for (int z = 0; z <= FLOOR_EDGE; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }

    static Vec3 standingAt(GameTestHelper helper, int x, int z) {
        return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, 2, z)));
    }

    static CompanionEntity ownedCompanion(GameTestHelper helper, ServerPlayer owner, Vec3 position) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "test setup: companion creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setPos(position.x, position.y, position.z);
        companion.setMode(CompanionMode.STAY);
        helper.getLevel().addFreshEntity(companion);
        return companion;
    }

    static Vec3 platformInFarChunk(ServerLevel level, ChunkPos chunk) {
        level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunk(chunk.x, chunk.z);
        BlockPos floor = new BlockPos(chunk.getMiddleBlockX(), FAR_PLATFORM_Y, chunk.getMiddleBlockZ());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(floor.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        return Vec3.atBottomCenterOf(floor.above());
    }
}
