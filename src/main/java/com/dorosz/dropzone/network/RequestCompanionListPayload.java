package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestCompanionListPayload() implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, RequestCompanionListPayload> STREAM_CODEC =
            CustomPacketPayload.codec(RequestCompanionListPayload::write, RequestCompanionListPayload::new);
    public static final CustomPacketPayload.Type<RequestCompanionListPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "request_companion_list"));

    private RequestCompanionListPayload(FriendlyByteBuf buffer) {
        this();
    }

    private void write(FriendlyByteBuf buffer) {
    }

    @Override
    public CustomPacketPayload.Type<RequestCompanionListPayload> type() {
        return TYPE;
    }
}
