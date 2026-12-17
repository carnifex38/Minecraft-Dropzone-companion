package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.chat.ChatCommand;
import com.dorosz.dropzone.chat.ChatCommandHandler;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerPlayer;

public final class PartyOrders {
    private PartyOrders() {}

    public static void apply(ServerPlayer player, List<Integer> entityIds, PartyOrderKind kind) {
        List<CompanionEntity> targets = ownedTargets(player, entityIds);
        if (targets.isEmpty()) {
            return;
        }
        switch (kind) {
            case FOLLOW -> {
                for (CompanionEntity companion : targets) {
                    ChatCommandHandler.handle(companion, player, ChatCommand.FOLLOW);
                }
            }
            case HOLD -> {
                for (CompanionEntity companion : targets) {
                    ChatCommandHandler.hold(companion, player);
                }
            }
            case NEXT_STANCE -> {
                CombatStance next = targets.get(0).getStance().next();
                for (CompanionEntity companion : targets) {
                    ChatCommandHandler.setStance(companion, player, next);
                }
            }
        }
    }

    private static List<CompanionEntity> ownedTargets(ServerPlayer player, List<Integer> entityIds) {
        List<CompanionEntity> targets = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (int entityId : entityIds) {
            if (seen.add(entityId)
                    && player.level().getEntity(entityId) instanceof CompanionEntity companion
                    && companion.isAlive()
                    && companion.isOwnedBy(player)) {
                targets.add(companion);
            }
        }
        return targets;
    }
}
