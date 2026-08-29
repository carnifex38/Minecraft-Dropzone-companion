package com.dorosz.dropzone;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.ai.work.CompanionWorkGoal;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.ai.work.WorkJobBehaviorRegistry;
import com.dorosz.dropzone.ai.work.mining.MiningJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
                        .then(
                                Commands.literal("debugwork")
                                        .requires(source -> source.hasPermission(2))
                                        .then(
                                                Commands.literal("start")
                                                        .then(
                                                                Commands.argument("companion", EntityArgument.entity())
                                                                        .executes(DropzoneCommands::debugWorkStart)
                                                        )
                                        )
                                        .then(
                                                Commands.literal("next")
                                                        .then(
                                                                Commands.argument("companion", EntityArgument.entity())
                                                                        .executes(DropzoneCommands::debugWorkNext)
                                                        )
                                        )
                                        .then(
                                                Commands.literal("status")
                                                        .then(
                                                                Commands.argument("companion", EntityArgument.entity())
                                                                        .executes(DropzoneCommands::debugWorkStatus)
                                                        )
                                        )
                                        .then(
                                                Commands.literal("reset")
                                                        .then(
                                                                Commands.argument("companion", EntityArgument.entity())
                                                                        .executes(DropzoneCommands::debugWorkReset)
                                                        )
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
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone mining debug tracking: " + (enabled ? "ON" : "OFF")),
                false
        );
        return 1;
    }

    private static int debugWorkStart(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CompanionWorkGoal workGoal = resolveWorkGoal(context);
        workGoal.debugForceEvaluationNow();
        context.getSource().sendSuccess(
                () -> Component.literal("Forced an immediate Work evaluation - the top eligible job in priority order should start within a tick."),
                true
        );
        return 1;
    }

    private static int debugWorkNext(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CompanionWorkGoal workGoal = resolveWorkGoal(context);
        WorkJob skipped = workGoal.debugSkipCurrentJob();
        if (skipped == null) {
            context.getSource().sendSuccess(
                    () -> Component.literal("No job is currently active or eligible to skip."), true
            );
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Skipped " + skipped + " for 10 seconds - the next eligible job in priority order should start within a tick."),
                true
        );
        return 1;
    }

    private static int debugWorkStatus(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CompanionEntity companion = resolveCompanion(context);
        CompanionWorkGoal workGoal = companion.getWorkGoal();

        List<String> lines = new ArrayList<>();
        lines.add("mode=" + companion.getMode());
        lines.add("activeJob=" + workGoal.activeJob());
        for (WorkJob job : companion.getWorkJobOrder()) {
            WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
            if (behavior == null) {
                lines.add(job + ": enabled=" + companion.isJobEnabled(job) + " (no behavior registered)");
                continue;
            }
            lines.add(job + ": enabled=" + companion.isJobEnabled(job) + " isDomainReady=" + behavior.isDomainReady(companion));
            if (behavior instanceof MiningJobBehavior miningBehavior) {
                lines.addAll(miningBehavior.diagnose(companion));
            }
        }

        for (String line : lines) {
            context.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    private static int debugWorkReset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CompanionEntity companion = resolveCompanion(context);
        for (WorkJob job : WorkJob.values()) {
            WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
            if (behavior != null) {
                behavior.debugReset(companion);
            }
        }
        companion.getWorkGoal().debugForceEvaluationNow();
        context.getSource().sendSuccess(
                () -> Component.literal("Reset Work Timer state for every registered job and forced an immediate evaluation."),
                true
        );
        return 1;
    }

    private static final SimpleCommandExceptionType NOT_A_COMPANION =
            new SimpleCommandExceptionType(Component.literal("That entity is not a Dropzone companion."));

    private static CompanionWorkGoal resolveWorkGoal(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return resolveCompanion(context).getWorkGoal();
    }

    private static CompanionEntity resolveCompanion(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Entity target = EntityArgument.getEntity(context, "companion");
        if (!(target instanceof CompanionEntity companion)) {
            throw NOT_A_COMPANION.create();
        }
        return companion;
    }
}
