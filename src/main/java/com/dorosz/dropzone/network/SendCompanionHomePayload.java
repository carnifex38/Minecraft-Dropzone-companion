package com.dorosz.dropzone.network;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SendCompanionHomePayload(UUID companionId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SendCompanionHomePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SendCompanionHomePayload::write, SendCompanionHomePayload::new);
    public static final CustomPacketPayload.Type<SendCompanionHomePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "send_companion_home"));

    private SendCompanionHomePayload(FriendlyByteBuf buffer) {
        this(buffer.readUUID());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(this.companionId);
    }

    @Override
    public CustomPacketPayload.Type<SendCompanionHomePayload> type() {
        return TYPE;
    }
}
