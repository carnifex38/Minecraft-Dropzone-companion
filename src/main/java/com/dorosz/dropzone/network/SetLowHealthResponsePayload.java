package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.LowHealthResponse;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetLowHealthResponsePayload(int entityId, LowHealthResponse response) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetLowHealthResponsePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetLowHealthResponsePayload::write, SetLowHealthResponsePayload::new);
    public static final CustomPacketPayload.Type<SetLowHealthResponsePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_low_health_response"));

    private SetLowHealthResponsePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(LowHealthResponse.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.response);
    }

    @Override
    public CustomPacketPayload.Type<SetLowHealthResponsePayload> type() {
        return TYPE;
    }
}
