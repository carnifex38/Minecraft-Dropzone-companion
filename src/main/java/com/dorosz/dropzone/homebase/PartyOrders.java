package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.combat.BodyParts;
import com.dorosz.dropzone.ai.mining.OreBlocks;
import com.dorosz.dropzone.ai.mining.OreVein;
import com.dorosz.dropzone.chat.ChatCommand;
import com.dorosz.dropzone.chat.ChatCommandHandler;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class PartyOrders {
    public static final double MAX_AIM_DISTANCE = 48.0D;
    public static final double MAX_MINE_DISTANCE = 32.0D;

    private static final double AIM_DISTANCE_SLACK = 4.0D;
    private static final int[][] SPREAD_OFFSETS = {
            {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}
    };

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
                PartyOrderFeedback.release(player, targets);
            }
            case HOLD -> {
                for (CompanionEntity companion : targets) {
                    ChatCommandHandler.hold(companion, player);
                }
                PartyOrderFeedback.release(player, targets);
            }
            case NEXT_STANCE -> {
                CombatStance next = targets.get(0).getStance().next();
                for (CompanionEntity companion : targets) {
                    ChatCommandHandler.setStance(companion, player, next);
                }
            }
        }
    }

    public static Optional<LivingEntity> orderableCreature(@Nullable Entity aimedAt, Player commander) {
        if (aimedAt == null || !aimedAt.isPickable()) {
            return Optional.empty();
        }
        return BodyParts.creatureBehind(aimedAt)
                .filter(creature -> creature.isAlive() && !creature.isSpectator())
                .filter(creature -> !(creature instanceof CompanionEntity companion && companion.isOwnedBy(commander)));
    }

    public static void attack(ServerPlayer player, List<Integer> entityIds, int victimEntityId) {
        List<CompanionEntity> targets = ownedTargets(player, entityIds);
        LivingEntity victim = BodyParts.creatureBehind(player.serverLevel().getEntityOrPart(victimEntityId)).orElse(null);
        if (targets.isEmpty() || victim == null || !victim.isAlive()) {
            return;
        }
        List<CompanionEntity> attackers = new ArrayList<>();
        for (CompanionEntity companion : targets) {
            if (!refusesToAttack(companion, player, victim)) {
                ChatCommandHandler.attack(companion, player, victim);
                attackers.add(companion);
            }
        }
        if (attackers.isEmpty()) {
            player.displayClientMessage(Component.translatable("dropzone.message.attack_refused", victim.getDisplayName()), true);
        } else {
            PartyOrderFeedback.attackOutline(player, attackers, victim.getId());
        }
    }

    public static void blockOrder(ServerPlayer player, List<Integer> entityIds, PartyBlockOrderKind kind, BlockPos pos) {
        List<CompanionEntity> targets = ownedTargets(player, entityIds);
        if (targets.isEmpty() || !(player.level() instanceof ServerLevel level) || !level.hasChunkAt(pos)) {
            return;
        }
        double limit = (kind == PartyBlockOrderKind.MOVE ? MAX_AIM_DISTANCE : MAX_MINE_DISTANCE) + AIM_DISTANCE_SLACK;
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > limit * limit) {
            return;
        }
        switch (kind) {
            case MOVE -> moveTo(player, level, targets, pos);
            case MINE -> mine(player, level, targets, pos);
        }
    }

    private static void moveTo(ServerPlayer player, ServerLevel level, List<CompanionEntity> targets, BlockPos requested) {
        Set<BlockPos> claimed = new HashSet<>();
        List<CompanionEntity> movers = new ArrayList<>();
        BlockPos beamCell = null;
        for (CompanionEntity companion : targets) {
            Optional<HomePositioning.StandingSpot> spot = unclaimedSpotNear(level, companion, requested, claimed);
            if (spot.isPresent()) {
                ChatCommandHandler.moveTo(companion, player, spot.get().cell());
                movers.add(companion);
                if (beamCell == null) {
                    beamCell = spot.get().cell();
                }
            }
        }
        if (movers.isEmpty()) {
            player.displayClientMessage(Component.translatable("dropzone.message.move_no_spot"), true);
        } else {
            PartyOrderFeedback.moveBeam(player, movers, beamCell);
        }
    }

    private static Optional<HomePositioning.StandingSpot> unclaimedSpotNear(
            ServerLevel level, CompanionEntity companion, BlockPos requested, Set<BlockPos> claimed) {
        for (int[] offset : SPREAD_OFFSETS) {
            Optional<HomePositioning.StandingSpot> spot = HomePositioning.resolveSafeStandingSpot(level, companion, requested.offset(offset[0], 0, offset[1]));
            if (spot.isPresent() && claimed.add(spot.get().cell())) {
                return spot;
            }
        }
        return Optional.empty();
    }

    private static void mine(ServerPlayer player, ServerLevel level, List<CompanionEntity> targets, BlockPos orePos) {
        BlockState ore = level.getBlockState(orePos);
        if (!OreBlocks.isOre(ore)) {
            player.displayClientMessage(Component.translatable("dropzone.message.mine_not_ore"), true);
            return;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            player.displayClientMessage(Component.translatable("dropzone.message.mine_griefing_off"), true);
            return;
        }
        List<BlockPos> vein = OreVein.collect(level, orePos);
        List<CompanionEntity> miners = new ArrayList<>();
        for (CompanionEntity companion : targets) {
            if (companion.getMode() != CompanionMode.FOLLOW) {
                ChatCommandHandler.refuseMiningWhileHolding(companion, player);
            } else if (!companion.hasToolForDrops(PickaxeItem.class, ore)) {
                ChatCommandHandler.refuseMiningWithoutPickaxe(companion, player, ore);
            } else {
                ChatCommandHandler.mine(companion, player, ore, vein);
                miners.add(companion);
            }
        }
        PartyOrderFeedback.veinOutline(player, miners, vein);
    }

    public static boolean refusesToAttack(CompanionEntity companion, ServerPlayer commander, LivingEntity victim) {
        if (victim == commander || victim == companion) {
            return true;
        }
        if (victim instanceof Player other) {
            return !companion.isEnemyPlayer(other);
        }
        return victim instanceof TamableAnimal pet && pet.isTame();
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
