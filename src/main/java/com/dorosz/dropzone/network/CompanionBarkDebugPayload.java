package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionBarkDebugPayload(int entityId, int secondsUntilReady, int chattinessPercent) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionBarkDebugPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionBarkDebugPayload::write, CompanionBarkDebugPayload::new);

    public static final CustomPacketPayload.Type<CompanionBarkDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_bark"));

    private CompanionBarkDebugPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.secondsUntilReady);
        buffer.writeInt(this.chattinessPercent);
    }

    @Override
    public CustomPacketPayload.Type<CompanionBarkDebugPayload> type() {
        return TYPE;
    }
}
