package com.dorosz.dropzone;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.chat.NearbyCompanionResolver;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.profiling.AiProfiler;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.notice.NoticeFloor;
import com.dorosz.dropzone.social.notice.NoticeLevel;
import com.dorosz.dropzone.social.notice.NoticePlanner;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringBellRegistry;
import com.dorosz.dropzone.sparring.SparringRules;

import java.util.Locale;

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
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("dropzone")
                .then(
                        Commands.literal("debugprofile")
                                .requires(source -> source.hasPermission(2))
                                .executes(DropzoneCommands::toggleDebugProfile)
                );
        if (BuildKind.hasDebugTools()) {
            addDebugTools(root);
        }
        dispatcher.register(root);
    }

    private static void addDebugTools(LiteralArgumentBuilder<CommandSourceStack> root) {
        root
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
                                Commands.literal("debugstraight")
                                        .requires(source -> source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugStraight)
                        )
                        .then(
                                Commands.literal("debugmining")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugMining)
                        )
                        .then(
                                Commands.literal("debugbark")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugBark)
                        )
                        .then(
                                Commands.literal("debugkiting")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::toggleDebugKiting)
                        )
                        .then(
                                Commands.literal("debugbarkforce")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .then(
                                                Commands.argument("trigger", StringArgumentType.word())
                                                        .executes(DropzoneCommands::debugBarkForce)
                                        )
                        )
                        .then(
                                Commands.literal("debugpersonality")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::debugPersonalityGreeting)
                        )
                        .then(
                                Commands.literal("debugnotice")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .then(
                                                Commands.argument("moment", StringArgumentType.word())
                                                        .executes(DropzoneCommands::debugNoticeForce)
                                        )
                        )
                        .then(
                                Commands.literal("debugsparbout")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .executes(DropzoneCommands::debugSparringBoutOfTheirOwn)
                        )
                        .then(
                                Commands.literal("debugrelationship")
                                        .requires(source -> source.isPlayer() && source.hasPermission(2))
                                        .then(
                                                Commands.argument("points", IntegerArgumentType.integer())
                                                        .executes(DropzoneCommands::debugRelationshipAdjust)
                                        )
                        );
    }

    private static final int DEBUG_BOUT_BELL_REACH = 32;

    private static int debugSparringBoutOfTheirOwn(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        SparringBellBlockEntity bell = SparringBellRegistry.nearestBell(player.serverLevel(), player.blockPosition(), DEBUG_BOUT_BELL_REACH).orElse(null);
        if (bell == null) {
            context.getSource().sendFailure(Component.literal("No Sparring Bell within " + DEBUG_BOUT_BELL_REACH + " blocks."));
            return 0;
        }
        SparringRules.OwnBoutResult result = bell.tryABoutOfTheirOwn();
        String where = " (bell at " + bell.getBlockPos().toShortString() + ")";
        if (result == SparringRules.OwnBoutResult.STARTED) {
            context.getSource().sendSuccess(() -> Component.literal("A bout of their own has started" + where + "."), false);
            return 1;
        }
        context.getSource().sendFailure(Component.literal("No bout started" + where + ": " + switch (result) {
            case MATCH_RUNNING -> "a match is already running at this bell.";
            case BOARD_IN_USE -> "a companion is already on one of its pads.";
            case TOO_FEW_FREE_PADS -> "it needs two open pads inside the arena, one on each side unless it is set to Free-for-all.";
            case DANGER_NEAR -> "a hostile creature is near the arena.";
            case TOO_FEW_WILLING_COMPANIONS -> "fewer than two companions near it are free: each must be in Home mode, at full health, "
                    + "have Sparring switched on in the Work tab, and not be working, sleeping, watching or on an errand.";
            default -> "the bell could not start the match.";
        }));
        return 0;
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

    private static int toggleDebugKiting(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        boolean enabled = DebugSettings.toggleKitingDebug(player.getUUID());
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone kiting debug rendering: " + (enabled ? "ON" : "OFF")),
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

    private static int toggleDebugStraight(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context) {
        boolean enabled = DebugSettings.toggleStraightWalk();
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone straight-line walking: " + (enabled ? "ON" : "OFF")),
                true
        );
        return 1;
    }

    private static int toggleDebugProfile(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context) {
        boolean enabled = AiProfiler.toggle();
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone AI profiler: " + (enabled
                        ? "ON - a report lands in the server log every " + AiProfiler.REPORT_INTERVAL_TICKS / 20 + " seconds"
                        : "OFF")),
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

    private static int toggleDebugBark(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        boolean enabled = DebugSettings.toggleBarkDebug(player.getUUID());
        context.getSource().sendSuccess(
                () -> Component.literal("Dropzone bark debug rendering: " + (enabled ? "ON" : "OFF")),
                false
        );
        return 1;
    }

    private static int debugPersonalityGreeting(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CompanionEntity companion = NearbyCompanionResolver.nearest(player).orElse(null);
        if (companion == null) {
            context.getSource().sendFailure(Component.literal("No owned companion nearby."));
            return 0;
        }

        if (companion.speakLine(player, DialogueCategory.UNGATED, "greeting").isEmpty()) {
            context.getSource().sendFailure(Component.literal("No personality data loaded, or no greeting line for this companion's current tier."));
            return 0;
        }
        return 1;
    }

    private static int debugBarkForce(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CompanionEntity companion = NearbyCompanionResolver.nearest(player).orElse(null);
        if (companion == null) {
            context.getSource().sendFailure(Component.literal("No owned companion nearby."));
            return 0;
        }

        String trigger = StringArgumentType.getString(context, "trigger");
        if (companion.speakLine(player, DialogueCategory.UNGATED, trigger).isEmpty()) {
            context.getSource().sendFailure(Component.literal(
                    "No personality data loaded, or no '" + trigger + "' line for this companion's current tier."));
            return 0;
        }
        return 1;
    }

    private static int debugNoticeForce(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CompanionEntity companion = NearbyCompanionResolver.nearest(player).orElse(null);
        if (companion == null) {
            context.getSource().sendFailure(Component.literal("No owned companion nearby."));
            return 0;
        }

        String moment = StringArgumentType.getString(context, "moment").toLowerCase(Locale.ROOT);
        NoticeLevel level;
        companion.noticing().ledger().reset();
        NoticeFloor.clear(player.getUUID());
        switch (moment) {
            case "return" -> level = companion.noticing().onOwnerReturned(3L * NoticePlanner.LONG_ABSENCE_TICKS, () -> 1.0D);
            case "morning" -> level = companion.noticing().onOwnerWokeUp(() -> 1.0D);
            case "bedtime" -> level = companion.noticing().onOwnerWentToBed(() -> 1.0D);
            default -> {
                context.getSource().sendFailure(Component.literal("Unknown moment '" + moment + "'. Use return, morning or bedtime."));
                return 0;
            }
        }
        NoticeLevel forced = level;
        context.getSource().sendSuccess(
                () -> Component.literal("Forced " + moment + " with the highest roll: " + forced.name() + " (tier "
                        + companion.getRelationship(player.getUUID()).tier().name() + ", attentiveness "
                        + companion.getAttentiveness().name() + ")"),
                false
        );
        return 1;
    }

    private static int debugRelationshipAdjust(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CompanionEntity companion = NearbyCompanionResolver.nearest(player).orElse(null);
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
