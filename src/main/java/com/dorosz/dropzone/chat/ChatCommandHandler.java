package com.dorosz.dropzone.chat;

import java.util.Locale;
import java.util.Optional;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;

import net.minecraft.server.level.ServerPlayer;

public final class ChatCommandHandler {
    private ChatCommandHandler() {}

    public static Optional<String> handle(CompanionEntity companion, ServerPlayer player, ChatCommand command) {
        return switch (command) {
            case FOLLOW -> {
                companion.setMode(CompanionMode.FOLLOW);
                yield companion.speakLine(player, DialogueCategory.COMMAND_ACKNOWLEDGMENT, "chat.cmd_follow");
            }
            case GO_HOME -> {
                if (companion.getHomePos().isEmpty()) {
                    yield companion.speakLine(player, DialogueCategory.COMMAND_ACKNOWLEDGMENT, "chat.cmd_home_no_home_set");
                }
                PendingCompanionCommandQueue.enqueue(
                        player.getServer(), companion.getUUID(), player.getUUID(), PendingCompanionCommandQueue.Action.HOME);
                yield companion.speakLine(player, DialogueCategory.COMMAND_ACKNOWLEDGMENT, "chat.cmd_home");
            }
            case STANCE_PASSIVE -> setStance(companion, player, CombatStance.PASSIVE);
            case STANCE_DEFENSIVE -> setStance(companion, player, CombatStance.DEFENSIVE);
            case STANCE_REACTIVE -> setStance(companion, player, CombatStance.REACTIVE);
            case STANCE_AGGRESSIVE -> setStance(companion, player, CombatStance.AGGRESSIVE);
        };
    }

    private static Optional<String> setStance(CompanionEntity companion, ServerPlayer player, CombatStance stance) {
        companion.setStance(stance);
        return companion.speakLine(player, DialogueCategory.COMMAND_ACKNOWLEDGMENT, "chat.cmd_stance_" + stance.name().toLowerCase(Locale.ROOT));
    }
}
