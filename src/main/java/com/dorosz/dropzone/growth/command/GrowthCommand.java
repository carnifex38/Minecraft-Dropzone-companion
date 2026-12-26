package com.dorosz.dropzone.growth.command;

import com.dorosz.dropzone.BuildKind;
import java.util.Map;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.NearbyCompanionResolver;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.CombatXpSharing;
import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CombatProgress;
import com.dorosz.dropzone.growth.state.CombatXpAward;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class GrowthCommand {
    private static final int MAX_XP_STEP = 1_000_000;

    private GrowthCommand() {}

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        if (!BuildKind.hasDebugTools()) {
            return;
        }
        event.getDispatcher().register(
                Commands.literal("dropzone").then(
                        Commands.literal("growth")
                                .requires(source -> source.isPlayer() && source.hasPermission(2))
                                .then(Commands.literal("xp").then(
                                        Commands.argument("amount", IntegerArgumentType.integer(-MAX_XP_STEP, MAX_XP_STEP))
                                                .executes(GrowthCommand::grantXp)))
                                .then(Commands.literal("pick").then(
                                        Commands.argument("track", StringArgumentType.word()).then(
                                                Commands.argument("tier", IntegerArgumentType.integer(0)).then(
                                                        Commands.argument("slot", IntegerArgumentType.integer(0)).then(
                                                                Commands.argument("option", IntegerArgumentType.integer(0))
                                                                        .executes(GrowthCommand::pick))))))
                                .then(Commands.literal("clear").executes(GrowthCommand::clear))
                                .then(Commands.literal("dump").executes(GrowthCommand::dump))
                )
        );
    }

    private static Optional<CompanionEntity> target(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Optional<CompanionEntity> companion = NearbyCompanionResolver.nearest(player);
        if (companion.isEmpty()) {
            context.getSource().sendFailure(Component.literal("No owned companion nearby."));
        }
        return companion;
    }

    private static int grantXp(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Optional<CompanionEntity> companion = target(context);
        if (companion.isEmpty()) {
            return 0;
        }
        ServerPlayer player = context.getSource().getPlayerOrException();
        CombatXpAward award = GrowthService.addCombatXp(companion.get(), IntegerArgumentType.getInteger(context, "amount"));
        CombatXpSharing.announceWaitingPicks(companion.get(), player, award);
        context.getSource().sendSuccess(
                () -> Component.literal("Combat XP " + award.xpAfter() + ", level " + award.levelAfter()), false);
        return 1;
    }

    private static int pick(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Optional<CompanionEntity> companion = target(context);
        if (companion.isEmpty()) {
            return 0;
        }
        ServerPlayer player = context.getSource().getPlayerOrException();
        GrowthPicks.Request request = new GrowthPicks.Request(
                StringArgumentType.getString(context, "track"),
                IntegerArgumentType.getInteger(context, "tier"),
                IntegerArgumentType.getInteger(context, "slot"),
                IntegerArgumentType.getInteger(context, "option")
        );
        GrowthPicks.Result result = GrowthService.pick(companion.get(), player.getUUID(), request);
        if (result != GrowthPicks.Result.OK) {
            context.getSource().sendFailure(Component.literal("Pick refused: " + result.name()));
            return 0;
        }
        String perkId = companion.get().growth().pickAt(request.trackId(), request.tierIndex()).orElse("?");
        context.getSource().sendSuccess(() -> Component.literal("Picked " + perkId), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Optional<CompanionEntity> companion = target(context);
        if (companion.isEmpty()) {
            return 0;
        }
        GrowthService.resetPicks(companion.get());
        context.getSource().sendSuccess(() -> Component.literal("Growth picks cleared; Combat XP kept."), false);
        return 1;
    }

    private static int dump(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Optional<CompanionEntity> companion = target(context);
        if (companion.isEmpty()) {
            return 0;
        }
        ServerPlayer player = context.getSource().getPlayerOrException();
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        CompanionGrowth growth = companion.get().growth();
        GrowthPicks.Standing standing = GrowthService.standing(companion.get(), player.getUUID(), definitions);

        StringBuilder text = new StringBuilder();
        text.append("Growth ").append(definitions.rules().enabled() ? "enabled" : "disabled")
                .append(", data revision ").append(definitions.revision())
                .append(": ").append(definitions.perks().size()).append(" perks, ")
                .append(definitions.trees().size()).append(" trees\n");
        CombatProgress progress = GrowthService.progress(companion.get());
        text.append("Combat XP ").append(growth.combatXp()).append(", level ").append(standing.combatLevel())
                .append(" of ").append(definitions.rules().maxLevel())
                .append(progress.atMaxLevel() ? " (maximum)" : " (" + progress.xpIntoLevel() + " of " + progress.xpForNextLevel() + " to the next)")
                .append(", ").append(GrowthService.picksWaiting(companion.get(), player.getUUID())).append(" picks waiting")
                .append(", bond ").append(standing.bondTier().name())
                .append(", active lanes ").append(standing.activeLanes().stream().map(GrowthLane::jsonName).sorted().toList())
                .append("\n");
        Optional<TreeDefinition> tree = GrowthService.treeFor(growth, definitions);
        text.append("Tree ").append(tree.map(TreeDefinition::id).orElse("(none loaded)"));
        if (!growth.treeOverride().isEmpty()) {
            text.append(" (override \"").append(growth.treeOverride()).append("\")");
        }
        text.append("\n");
        if (!companion.get().keepsake().isEmpty()) {
            text.append("Keepsake ").append(companion.get().keepsake().stack().getHoverName().getString())
                    .append(" backing ").append(companion.get().keepsake().trackId())
                    .append(" tier ").append(companion.get().keepsake().tierIndex()).append("\n");
        }
        if (growth.pickCount() == 0) {
            text.append("No picks.");
        }
        for (Map.Entry<String, Map<Integer, String>> track : growth.picksView().entrySet()) {
            for (Map.Entry<Integer, String> pick : track.getValue().entrySet()) {
                String perkId = pick.getValue();
                String state = !definitions.perk(perkId).isPresent() ? "inert, perk not loaded"
                        : definitions.unavailablePerks().contains(perkId) ? "inert, mod missing" : "active";
                text.append(track.getKey()).append(" tier ").append(pick.getKey()).append(": ").append(perkId)
                        .append(" (").append(state).append(")\n");
            }
        }
        String report = text.toString().stripTrailing();
        context.getSource().sendSuccess(() -> Component.literal(report), false);
        return 1;
    }
}
