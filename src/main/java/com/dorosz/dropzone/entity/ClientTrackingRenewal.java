package com.dorosz.dropzone.entity;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class ClientTrackingRenewal {
    private ClientTrackingRenewal() {}

    public static final double FAR_MOVE_BLOCKS = 32.0D;

    public static boolean isFarMove(Vec3 from, Vec3 to) {
        return from.distanceToSqr(to) > FAR_MOVE_BLOCKS * FAR_MOVE_BLOCKS;
    }

    public static void renewAfterFarMove(Entity entity, Vec3 from) {
        if (isFarMove(from, entity.position())) {
            renew(entity);
        }
    }

    public static void renew(Entity entity) {
        if (entity.isRemoved() || !(entity.level() instanceof ServerLevel level) || level.getEntity(entity.getId()) != entity) {
            return;
        }
        ServerChunkCache chunkSource = level.getChunkSource();
        chunkSource.removeEntity(entity);
        chunkSource.addEntity(entity);
    }
}
