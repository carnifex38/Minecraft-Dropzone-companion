package com.dorosz.dropzone.network;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringMatchRule;
import com.dorosz.dropzone.sparring.SparringSpectatorRule;
import com.dorosz.dropzone.sparring.SparringTalents;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SparringBellActionPayload(BlockPos bell, Action action, BlockPos pad, UUID companionId, int value) implements CustomPacketPayload {
    public enum Action {
        ASSIGN,
        REMOVE,
        SET_TEAM_SIZE,
        SET_PAD_SIDE,
        SET_RESTORE_HEALTH,
        RING,
        SET_ARENA,
        SET_ARENA_CENTRE,
        SET_MATCH_RULE,
        SET_TALENTS,
        SET_SPECTATORS
    }

    private static final UUID NO_COMPANION = new UUID(0L, 0L);
    private static final int ARENA_SHAPES = SparringArena.Shape.values().length;

    public static final StreamCodec<FriendlyByteBuf, SparringBellActionPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SparringBellActionPayload::write, SparringBellActionPayload::new);
    public static final CustomPacketPayload.Type<SparringBellActionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "sparring_bell_action"));

    public static SparringBellActionPayload assign(BlockPos bell, BlockPos pad, UUID companionId) {
        return new SparringBellActionPayload(bell, Action.ASSIGN, pad, companionId, 0);
    }

    public static SparringBellActionPayload remove(BlockPos bell, UUID companionId) {
        return new SparringBellActionPayload(bell, Action.REMOVE, bell, companionId, 0);
    }

    public static SparringBellActionPayload teamSize(BlockPos bell, int teamSize) {
        return new SparringBellActionPayload(bell, Action.SET_TEAM_SIZE, bell, NO_COMPANION, teamSize);
    }

    public static SparringBellActionPayload padSide(BlockPos bell, BlockPos pad, int side) {
        return new SparringBellActionPayload(bell, Action.SET_PAD_SIDE, pad, NO_COMPANION, side);
    }

    public static SparringBellActionPayload restoreHealth(BlockPos bell, boolean restoreHealth) {
        return new SparringBellActionPayload(bell, Action.SET_RESTORE_HEALTH, bell, NO_COMPANION, restoreHealth ? 1 : 0);
    }

    public static SparringBellActionPayload arena(BlockPos bell, SparringArena arena) {
        return new SparringBellActionPayload(bell, Action.SET_ARENA, bell, NO_COMPANION, arena.size() * ARENA_SHAPES + arena.shape().ordinal());
    }

    public static SparringBellActionPayload arenaCentre(BlockPos bell, BlockPos clickedBlock) {
        return new SparringBellActionPayload(bell, Action.SET_ARENA_CENTRE, clickedBlock, NO_COMPANION, 0);
    }

    public SparringArena.Shape arenaShape() {
        return SparringArena.Shape.byIndex(Math.floorMod(this.value, ARENA_SHAPES));
    }

    public int arenaSize() {
        return Math.floorDiv(this.value, ARENA_SHAPES);
    }

    public static SparringBellActionPayload matchRule(BlockPos bell, SparringMatchRule rule) {
        return new SparringBellActionPayload(bell, Action.SET_MATCH_RULE, bell, NO_COMPANION, rule.encoded());
    }

    public static SparringBellActionPayload talents(BlockPos bell, SparringTalents talents) {
        return new SparringBellActionPayload(bell, Action.SET_TALENTS, bell, NO_COMPANION, talents.ordinal());
    }

    public static SparringBellActionPayload spectators(BlockPos bell, SparringSpectatorRule rule) {
        return new SparringBellActionPayload(bell, Action.SET_SPECTATORS, bell, NO_COMPANION, rule.ordinal());
    }

    public static SparringBellActionPayload ring(BlockPos bell) {
        return new SparringBellActionPayload(bell, Action.RING, bell, NO_COMPANION, 0);
    }

    private SparringBellActionPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readEnum(Action.class), buffer.readBlockPos(), buffer.readUUID(), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.bell);
        buffer.writeEnum(this.action);
        buffer.writeBlockPos(this.pad);
        buffer.writeUUID(this.companionId);
        buffer.writeVarInt(this.value);
    }

    @Override
    public CustomPacketPayload.Type<SparringBellActionPayload> type() {
        return TYPE;
    }
}
