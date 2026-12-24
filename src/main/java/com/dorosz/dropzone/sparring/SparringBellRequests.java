package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.network.SparringBellActionPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class SparringBellRequests {
    private SparringBellRequests() {}

    public static void handle(ServerPlayer player, SparringBellActionPayload payload) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.bell();
        if (player.isSpectator() || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SparringBellBlockEntity bell)) {
            return;
        }
        if (payload.action() == SparringBellActionPayload.Action.SET_ARENA_CENTRE) {
            BlockPos clicked = payload.pad();
            if (level.isLoaded(clicked) && player.distanceToSqr(Vec3.atCenterOf(clicked)) <= SparringRules.BOARD_REACH * SparringRules.BOARD_REACH) {
                bell.setArenaCentre(clicked.equals(pos) ? pos : clicked.above());
            }
            return;
        }
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > SparringRules.BOARD_REACH * SparringRules.BOARD_REACH) {
            return;
        }
        switch (payload.action()) {
            case ASSIGN -> bell.assign(player, payload.pad(), payload.companionId());
            case REMOVE -> bell.remove(player, payload.companionId());
            case SET_TEAM_SIZE -> bell.setTeamSize(payload.value());
            case SET_MATCH_RULE -> bell.setMatchRule(payload.value());
            case SET_TALENTS -> bell.setTalents(payload.value());
            case SET_SPECTATORS -> bell.setSpectatorRule(payload.value());
            case SET_PAD_SIDE -> bell.setPadSide(payload.pad(), payload.value());
            case SET_RESTORE_HEALTH -> bell.setRestoreHealth(payload.value() != 0);
            case RING -> bell.ring(player);
            case SET_ARENA -> bell.setArena(payload.arenaShape(), payload.arenaSize());
            case SET_ARENA_CENTRE -> { }
        }
    }
}
