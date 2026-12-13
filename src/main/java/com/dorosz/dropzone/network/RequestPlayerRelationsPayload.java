package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestPlayerRelationsPayload() implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, RequestPlayerRelationsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(RequestPlayerRelationsPayload::write, RequestPlayerRelationsPayload::new);
    public static final CustomPacketPayload.Type<RequestPlayerRelationsPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "request_player_relations"));

    private RequestPlayerRelationsPayload(FriendlyByteBuf buffer) {
        this();
    }

    private void write(FriendlyByteBuf buffer) {
    }

    @Override
    public CustomPacketPayload.Type<RequestPlayerRelationsPayload> type() {
        return TYPE;
    }
}
