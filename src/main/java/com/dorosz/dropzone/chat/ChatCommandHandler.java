package com.dorosz.dropzone.chat;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.dorosz.dropzone.ai.combat.CompanionOrderedAttackGoal;
import com.dorosz.dropzone.ai.mining.CompanionMineOrder;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ChatCommandHandler {
    private ChatCommandHandler() {}

    public static Optional<String> handle(CompanionEntity companion, ServerPlayer player, ChatCommand command) {
        return switch (command) {
            case FOLLOW -> {
                if (!CompanionParty.tryJoin(companion, player)) {
                    player.displayClientMessage(CompanionParty.partyFullMessage(player.getServer(), player), false);
                    yield Optional.empty();
                }
                companion.dropTheCurrentTaskForANewOrder();
                yield acknowledge(companion, player, "chat.cmd_follow", Component.translatable("dropzone.message.now_following"));
            }
            case GO_HOME -> {
                if (companion.getHomePos().isEmpty()) {
                    yield acknowledge(companion, player, "chat.cmd_home_no_home_set", Component.translatable("dropzone.message.no_home_set"));
                }
                companion.dropTheCurrentTaskForANewOrder();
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

    public static Optional<String> attack(CompanionEntity companion, ServerPlayer player, LivingEntity victim) {
        companion.dropTheCurrentTaskForANewOrder();
        companion.attackOrder().issue(victim.getUUID(), companion.level().getGameTime() + CompanionOrderedAttackGoal.ORDER_DURATION_TICKS);
        return acknowledge(companion, player, "chat.cmd_attack", victim.getDisplayName().getString(),
                Component.translatable("dropzone.message.now_attacking", victim.getDisplayName()));
    }

    public static Optional<String> moveTo(CompanionEntity companion, ServerPlayer player, BlockPos post) {
        companion.dropTheCurrentTaskForANewOrder();
        companion.holdAt(post);
        return acknowledge(companion, player, "chat.cmd_move", Component.translatable("dropzone.message.now_moving"));
    }

    public static Optional<String> mine(CompanionEntity companion, ServerPlayer player, BlockState ore, List<BlockPos> vein) {
        companion.dropTheCurrentTaskForANewOrder();
        companion.mineOrder().issue(vein, companion.level().getGameTime() + CompanionMineOrder.DURATION_TICKS);
        return acknowledge(companion, player, "chat.cmd_mine", ore.getBlock().getName().getString(),
                Component.translatable("dropzone.message.now_mining", ore.getBlock().getName(), vein.size()));
    }

    public static Optional<String> refuseMiningWithoutPickaxe(CompanionEntity companion, ServerPlayer player, BlockState ore) {
        return acknowledge(companion, player, "chat.cmd_mine_no_pickaxe", ore.getBlock().getName().getString(),
                Component.translatable("dropzone.message.mine_no_pickaxe", companion.getDisplayName(), ore.getBlock().getName()));
    }

    public static void refuseMiningWhileHolding(CompanionEntity companion, ServerPlayer player) {
        player.displayClientMessage(Component.translatable("dropzone.message.mine_holding", companion.getDisplayName()), true);
    }

    public static Optional<String> hold(CompanionEntity companion, ServerPlayer player) {
        companion.dropTheCurrentTaskForANewOrder();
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
        return acknowledge(companion, player, triggerKey, "", fallback);
    }

    private static Optional<String> acknowledge(CompanionEntity companion, ServerPlayer player, String triggerKey, String detail, Component fallback) {
        Optional<String> spoken = companion.speakLine(player, DialogueCategory.COMMAND_ACKNOWLEDGMENT, triggerKey, detail);
        if (spoken.isEmpty() || !ChatConfigRegistry.allows(player.getUUID(), DialogueCategory.COMMAND_ACKNOWLEDGMENT, player.getRandom())) {
            player.displayClientMessage(fallback, true);
        }
        return spoken;
    }
}
