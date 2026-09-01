package com.dorosz.dropzone.network;

import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DebugPacketDistribution {
    private DebugPacketDistribution() {}

    public static boolean sendToAuthorizedTrackingPlayers(
            ServerLevel serverLevel, Mob mob, Predicate<UUID> enabledCheck, CustomPacketPayload payload
    ) {
        boolean sent = false;
        double trackingRange = mob.getType().clientTrackingRange() * 16.0D;
        double trackingRangeSqr = trackingRange * trackingRange;
        for (ServerPlayer player : serverLevel.getChunkSource().chunkMap.getPlayers(mob.chunkPosition(), false)) {
            if (enabledCheck.test(player.getUUID())
                    && player.createCommandSourceStack().hasPermission(2)
                    && player.distanceToSqr(mob) <= trackingRangeSqr) {
                PacketDistributor.sendToPlayer(player, payload);
                sent = true;
            }
        }
        return sent;
    }
}
