package com.dorosz.dropzone.chat;

import java.util.Locale;
import java.util.Optional;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ChatCommandHandler {
    private ChatCommandHandler() {}

    public static Optional<String> handle(CompanionEntity companion, ServerPlayer player, ChatCommand command) {
        return switch (command) {
            case FOLLOW -> {
                if (!CompanionParty.tryJoin(companion, player)) {
                    player.displayClientMessage(CompanionParty.partyFullMessage(player.getServer(), player), false);
                    yield Optional.empty();
                }
                yield acknowledge(companion, player, "chat.cmd_follow", Component.translatable("dropzone.message.now_following"));
            }
            case GO_HOME -> {
                if (companion.getHomePos().isEmpty()) {
                    yield acknowledge(companion, player, "chat.cmd_home_no_home_set", Component.translatable("dropzone.message.no_home_set"));
                }
                PendingCompanionCommandQueue.enqueue(
                        player.getServer(), companion.getUUID(), player.getUUID(), PendingCompanionCommandQueue.Action.HOME);
                yield acknowledge(companion, player, "chat.cmd_home", Component.translatable("dropzone.message.now_heading_home"));
            }
            case STANCE_PASSIVE -> setStance(companion, player, CombatStance.PASSIVE);
            case STANCE_DEFENSIVE -> setStance(companion, player, CombatStance.DEFENSIVE);
            case STANCE_REACTIVE -> setStance(companion, player, CombatStance.REACTIVE);
            case STANCE_AGGRESSIVE -> setStance(companion, player, CombatStance.AGGRESSIVE);
        };
    }

    public static Optional<String> hold(CompanionEntity companion, ServerPlayer player) {
        companion.setMode(CompanionMode.STAY);
        return acknowledge(companion, player, "chat.cmd_hold", Component.translatable("dropzone.message.now_holding"));
    }

    public static Optional<String> setStance(CompanionEntity companion, ServerPlayer player, CombatStance stance) {
        companion.setStance(stance);
        Component fallback = Component.translatable("dropzone.message.stance_set", Component.translatable(stanceLabelKey(stance)));
        return acknowledge(companion, player, "chat.cmd_stance_" + stance.name().toLowerCase(Locale.ROOT), fallback);
    }

    private static String stanceLabelKey(CombatStance stance) {
        return "dropzone.stance." + stance.name().toLowerCase(Locale.ROOT);
    }

    private static Optional<String> acknowledge(CompanionEntity companion, ServerPlayer player, String triggerKey, Component fallback) {
        Optional<String> spoken = companion.speakLine(player, DialogueCategory.COMMAND_ACKNOWLEDGMENT, triggerKey);
        if (spoken.isEmpty() || !ChatConfigRegistry.allows(player.getUUID(), DialogueCategory.COMMAND_ACKNOWLEDGMENT, player.getRandom())) {
            player.displayClientMessage(fallback, true);
        }
        return spoken;
    }
}
