package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionSpeechPayload(int entityId, String line) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionSpeechPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionSpeechPayload::write, CompanionSpeechPayload::new);

    public static final CustomPacketPayload.Type<CompanionSpeechPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "speech_bubble"));

    private CompanionSpeechPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.line);
    }

    @Override
    public CustomPacketPayload.Type<CompanionSpeechPayload> type() {
        return TYPE;
    }
}
