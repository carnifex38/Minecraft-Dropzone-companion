package com.dorosz.dropzone.growth.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestGrowthStatePayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, RequestGrowthStatePayload> STREAM_CODEC =
            CustomPacketPayload.codec(RequestGrowthStatePayload::write, RequestGrowthStatePayload::new);
    public static final CustomPacketPayload.Type<RequestGrowthStatePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "request_growth_state"));

    private RequestGrowthStatePayload(FriendlyByteBuf buffer) {
        this(buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<RequestGrowthStatePayload> type() {
        return TYPE;
    }
}
