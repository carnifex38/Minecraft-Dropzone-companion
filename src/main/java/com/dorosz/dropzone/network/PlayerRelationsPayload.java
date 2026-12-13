package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.social.PlayerRelations;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PlayerRelationsPayload(PlayerRelations.Snapshot snapshot) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, PlayerRelationsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(PlayerRelationsPayload::write, PlayerRelationsPayload::new);
    public static final CustomPacketPayload.Type<PlayerRelationsPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "player_relations"));

    private PlayerRelationsPayload(FriendlyByteBuf buffer) {
        this(new PlayerRelations.Snapshot(buffer.readBoolean(), readEntries(buffer), readEntries(buffer)));
    }

    private static List<PlayerRelations.Entry> readEntries(FriendlyByteBuf buffer) {
        int count = Math.min(buffer.readVarInt(), PlayerRelations.MAX_PLAYERS_PER_LIST);
        List<PlayerRelations.Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(new PlayerRelations.Entry(buffer.readUUID(), buffer.readUtf(PlayerRelations.MAX_NAME_LENGTH)));
        }
        return entries;
    }

    private static void writeEntries(FriendlyByteBuf buffer, List<PlayerRelations.Entry> entries) {
        buffer.writeVarInt(entries.size());
        for (PlayerRelations.Entry entry : entries) {
            buffer.writeUUID(entry.id());
            buffer.writeUtf(entry.name(), PlayerRelations.MAX_NAME_LENGTH);
        }
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(this.snapshot.protectFromOwner());
        writeEntries(buffer, this.snapshot.allies());
        writeEntries(buffer, this.snapshot.enemies());
    }

    @Override
    public CustomPacketPayload.Type<PlayerRelationsPayload> type() {
        return TYPE;
    }
}
