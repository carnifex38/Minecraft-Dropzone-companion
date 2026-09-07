package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionListPayload(List<Entry> entries) implements CustomPacketPayload {
    public record Entry(UUID companionId, String name, String skinId, String skinUrl, String dimensionId) {}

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
            entries.add(new Entry(buffer.readUUID(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf()));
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
        }
    }

    @Override
    public CustomPacketPayload.Type<CompanionListPayload> type() {
        return TYPE;
    }
}
