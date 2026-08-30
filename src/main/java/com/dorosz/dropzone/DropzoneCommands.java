package com.dorosz.dropzone;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Dropzone.MODID)
public class DropzoneCommands {

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("dropzone")
                        .then(
                                Commands.literal("debugpath")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugPath)
                        )
                        .then(
                                Commands.literal("debugcombat")
                                        .requires(source -> source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugCombat)
                        )
                        .then(
                                Commands.literal("debugmining")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugMining)
                        )
        );
    }

    private static int toggleDebugPath(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        boolean enabled = DebugSettings.togglePathDebug(player.getUUID());
        if (!enabled) {
            PacketDistributor.sendToPlayer(
                    player,
                    new CompanionPathDebugClearPayload(CompanionPathDebugClearPayload.ALL_ENTITIES)
            );
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone path debug rendering: " + (enabled ? "ON" : "OFF")),
                false
        );
        return 1;
    }

    private static int toggleDebugCombat(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context) {
        boolean enabled = DebugSettings.toggleCombatDebug();
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone combat debug logging: " + (enabled ? "ON" : "OFF")),
                true
        );
        return 1;
    }

    private static int toggleDebugMining(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        boolean enabled = DebugSettings.toggleMiningDebug(player.getUUID());
        if (!enabled) {
            PacketDistributor.sendToPlayer(
                    player,
                    new CompanionMiningDebugClearPayload(CompanionMiningDebugClearPayload.ALL_ENTITIES)
            );
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone mining debug rendering: " + (enabled ? "ON" : "OFF")),
                false
        );
        return 1;
    }
}
