package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.interaction.InteractionStyle;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class PendingAssignmentLifecycle {
    private PendingAssignmentLifecycle() {}

    public static Component homeInstruction(InteractionStyle style) {
        return style == InteractionStyle.RIGHT_CLICK_OPENS
                ? Component.translatable("dropzone.message.right_click_home")
                : homeInstruction();
    }

    public static Component homeInstruction() {
        return Component.translatable("dropzone.message.sneak_right_click_home", Component.keybind("key.sneak"));
    }

    public static void cancelForCompanion(MinecraftServer server, UUID companionId, Component message) {
        notifyPlayers(server, PendingAssignmentState.cancelForCompanion(companionId), message);
    }

    public static void notifyPlayers(MinecraftServer server, Set<UUID> playerIds, Component message) {
        for (UUID playerId : playerIds) {
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player != null) {
                player.displayClientMessage(message, true);
            }
        }
    }
}
