package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PersonalityRosterPayload(List<Entry> entries) implements CustomPacketPayload {
    public record Entry(String id, String displayName) {}

    public static final StreamCodec<FriendlyByteBuf, PersonalityRosterPayload> STREAM_CODEC =
            CustomPacketPayload.codec(PersonalityRosterPayload::write, PersonalityRosterPayload::new);
    public static final CustomPacketPayload.Type<PersonalityRosterPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "personality_roster"));

    private PersonalityRosterPayload(FriendlyByteBuf buffer) {
        this(readEntries(buffer));
    }

    private static List<Entry> readEntries(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(new Entry(buffer.readUtf(), buffer.readUtf()));
        }
        return entries;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entries.size());
        for (Entry entry : this.entries) {
            buffer.writeUtf(entry.id());
            buffer.writeUtf(entry.displayName());
        }
    }

    @Override
    public CustomPacketPayload.Type<PersonalityRosterPayload> type() {
        return TYPE;
    }
}
