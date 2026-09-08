package com.dorosz.dropzone;

import java.util.List;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.RelationshipTier;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Dropzone.MODID)
public class DropzoneCommands {
    private static final double NEARBY_COMPANION_RADIUS = 16.0D;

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
                        .then(
                                Commands.literal("debugpersonality")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::debugPersonalityGreeting)
                        )
                        .then(
                                Commands.literal("debugrelationship")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .then(
                                                Commands.argument("points", IntegerArgumentType.integer())
                                                        .executes(DropzoneCommands::debugRelationshipAdjust)
                                        )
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

    private static CompanionEntity findNearestOwnedCompanion(ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(NEARBY_COMPANION_RADIUS);
        return player.level().getEntitiesOfClass(CompanionEntity.class, area).stream()
                .filter(candidate -> candidate.isOwnedBy(player))
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr))
                .orElse(null);
    }

    private static int debugPersonalityGreeting(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CompanionEntity companion = findNearestOwnedCompanion(player);
        if (companion == null) {
            context.getSource().sendFailure(Component.literal("No owned companion nearby."));
            return 0;
        }

        PersonalityDefinition personality = companion.resolvePersonality().orElseGet(() -> {
            Map.Entry<ResourceLocation, PersonalityDefinition> any = PersonalityRegistry.all().entrySet().stream().findFirst().orElse(null);
            if (any == null) {
                return null;
            }
            companion.setPersonalityId(any.getKey().toString());
            return any.getValue();
        });
        if (personality == null) {
            context.getSource().sendFailure(Component.literal("No personality data loaded."));
            return 0;
        }

        RelationshipTier tier = companion.getRelationship(player.getUUID()).tier();
        List<String> lines = personality.linesFor("greeting", tier);
        if (lines.isEmpty()) {
            context.getSource().sendFailure(Component.literal(personality.displayName() + " has no greeting line for " + tier.name() + " tier."));
            return 0;
        }
        String line = lines.get(player.getRandom().nextInt(lines.size()));
        player.displayClientMessage(Component.literal(line), false);
        return 1;
    }

    private static int debugRelationshipAdjust(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CompanionEntity companion = findNearestOwnedCompanion(player);
        if (companion == null) {
            context.getSource().sendFailure(Component.literal("No owned companion nearby."));
            return 0;
        }

        int delta = IntegerArgumentType.getInteger(context, "points");
        RelationshipTier before = companion.getRelationship(player.getUUID()).tier();
        RelationshipTier after = companion.adjustRelationshipPoints(player.getUUID(), delta);
        int points = companion.getRelationship(player.getUUID()).points();
        context.getSource().sendSuccess(
                () -> Component.literal("Relationship points: " + points + " (tier: " + after.name()
                        + (after != before ? ", changed from " + before.name() : "") + ")"),
                false
        );
        return 1;
    }
}
