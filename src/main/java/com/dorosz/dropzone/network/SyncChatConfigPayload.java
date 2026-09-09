package com.dorosz.dropzone.network;

import java.util.EnumMap;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.ChatConfigSnapshot;
import com.dorosz.dropzone.chat.DialogueCategory;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncChatConfigPayload(ChatConfigSnapshot snapshot) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SyncChatConfigPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SyncChatConfigPayload::write, SyncChatConfigPayload::new);
    public static final CustomPacketPayload.Type<SyncChatConfigPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "sync_chat_config"));

    private SyncChatConfigPayload(FriendlyByteBuf buffer) {
        this(readSnapshot(buffer));
    }

    private static ChatConfigSnapshot readSnapshot(FriendlyByteBuf buffer) {
        boolean masterEnabled = buffer.readBoolean();
        boolean bubbleEnabled = buffer.readBoolean();
        Map<DialogueCategory, Boolean> enabled = new EnumMap<>(DialogueCategory.class);
        Map<DialogueCategory, Double> frequency = new EnumMap<>(DialogueCategory.class);
        for (DialogueCategory category : ChatConfigSnapshot.GATED_CATEGORIES) {
            enabled.put(category, buffer.readBoolean());
            frequency.put(category, buffer.readDouble());
        }
        return new ChatConfigSnapshot(masterEnabled, bubbleEnabled, Map.copyOf(enabled), Map.copyOf(frequency));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(this.snapshot.masterEnabled());
        buffer.writeBoolean(this.snapshot.bubbleEnabled());
        for (DialogueCategory category : ChatConfigSnapshot.GATED_CATEGORIES) {
            buffer.writeBoolean(this.snapshot.categoryEnabled().getOrDefault(category, true));
            buffer.writeDouble(this.snapshot.categoryFrequency().getOrDefault(category, 1.0));
        }
    }

    @Override
    public CustomPacketPayload.Type<SyncChatConfigPayload> type() {
        return TYPE;
    }
}
