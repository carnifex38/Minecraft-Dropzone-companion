package com.dorosz.dropzone.homebase;

import java.util.List;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.PartyOrderFeedbackPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PartyOrderFeedback {
    @FunctionalInterface
    public interface Sender {
        void send(ServerPlayer commander, PartyOrderFeedbackPayload payload);
    }

    private static volatile Sender sender = PartyOrderFeedback::deliver;

    private PartyOrderFeedback() {}

    public static Sender replaceSender(Sender replacement) {
        Sender previous = sender;
        sender = replacement;
        return previous;
    }

    static void moveBeam(ServerPlayer commander, List<CompanionEntity> movers, BlockPos standingCell) {
        send(commander, PartyFeedbackKind.MOVE, movers, PartyOrderFeedbackPayload.NO_TARGET, List.of(standingCell));
    }

    static void attackOutline(ServerPlayer commander, List<CompanionEntity> attackers, int victimEntityId) {
        send(commander, PartyFeedbackKind.ATTACK, attackers, victimEntityId, List.of());
    }

    static void veinOutline(ServerPlayer commander, List<CompanionEntity> miners, List<BlockPos> vein) {
        send(commander, PartyFeedbackKind.MINE, miners, PartyOrderFeedbackPayload.NO_TARGET, vein);
    }

    static void release(ServerPlayer commander, List<CompanionEntity> companions) {
        send(commander, PartyFeedbackKind.RELEASE, companions, PartyOrderFeedbackPayload.NO_TARGET, List.of());
    }

    private static void send(
            ServerPlayer commander, PartyFeedbackKind kind, List<CompanionEntity> companions, int targetEntityId, List<BlockPos> blocks
    ) {
        if (companions.isEmpty()) {
            return;
        }
        List<Integer> ids = companions.stream().map(CompanionEntity::getId).toList();
        sender.send(commander, new PartyOrderFeedbackPayload(kind, ids, targetEntityId, blocks));
    }

    private static void deliver(ServerPlayer commander, PartyOrderFeedbackPayload payload) {
        if (commander.connection != null && commander.connection.hasChannel(PartyOrderFeedbackPayload.TYPE)) {
            PacketDistributor.sendToPlayer(commander, payload);
        }
    }
}
