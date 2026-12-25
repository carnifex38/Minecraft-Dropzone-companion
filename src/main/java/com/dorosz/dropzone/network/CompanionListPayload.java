package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.formation.FormationSlot;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.DefeatRecovery;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionListPayload(List<Entry> entries) implements CustomPacketPayload {
    public record Entry(UUID companionId, String name, String skinId, String skinUrl, String dimensionId, BlockPos position,
                        boolean following, boolean manualSlot, int slotCol, int slotRow,
                        CompanionMode mode, float health, float maxHealth, long summonReadyAt, boolean awayRecovering,
                        int picksWaiting) {
        public static final float HEALTH_UNKNOWN = -1.0F;

        public long ticksUntilSummon(long gameTime) {
            return DefeatRecovery.ticksUntilSummon(this.summonReadyAt, gameTime);
        }

        public Optional<FormationSlot> slot() {
            return FormationSlot.of(this.slotCol, this.slotRow);
        }

        public boolean hasAPickWaiting() {
            return this.picksWaiting > 0;
        }

        public boolean healthKnown() {
            return this.health >= 0.0F && this.maxHealth > 0.0F;
        }
    }

    public static final StreamCodec<FriendlyByteBuf, CompanionListPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionListPayload::write, CompanionListPayload::new);
    public static final CustomPacketPayload.Type<CompanionListPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion_list"));

    private CompanionListPayload(FriendlyByteBuf buffer) {
        this(readEntries(buffer));
    }

    private static List<Entry> readEntries(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(new Entry(buffer.readUUID(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf(),
                    buffer.readBlockPos(), buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readEnum(CompanionMode.class), buffer.readFloat(), buffer.readFloat(), buffer.readVarLong(), buffer.readBoolean(),
                    buffer.readVarInt()));
        }
        return entries;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entries.size());
        for (Entry entry : this.entries) {
            buffer.writeUUID(entry.companionId());
            buffer.writeUtf(entry.name());
            buffer.writeUtf(entry.skinId());
            buffer.writeUtf(entry.skinUrl());
            buffer.writeUtf(entry.dimensionId());
            buffer.writeBlockPos(entry.position());
            buffer.writeBoolean(entry.following());
            buffer.writeBoolean(entry.manualSlot());
            buffer.writeVarInt(entry.slotCol());
            buffer.writeVarInt(entry.slotRow());
            buffer.writeEnum(entry.mode());
            buffer.writeFloat(entry.health());
            buffer.writeFloat(entry.maxHealth());
            buffer.writeVarLong(entry.summonReadyAt());
            buffer.writeBoolean(entry.awayRecovering());
            buffer.writeVarInt(entry.picksWaiting());
        }
    }

    @Override
    public CustomPacketPayload.Type<CompanionListPayload> type() {
        return TYPE;
    }
}
