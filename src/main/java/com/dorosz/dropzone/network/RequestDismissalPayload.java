package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestDismissalPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, RequestDismissalPayload> STREAM_CODEC =
            CustomPacketPayload.codec(RequestDismissalPayload::write, RequestDismissalPayload::new);
    public static final CustomPacketPayload.Type<RequestDismissalPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "request_dismissal"));

    private RequestDismissalPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<RequestDismissalPayload> type() {
        return TYPE;
    }
}
