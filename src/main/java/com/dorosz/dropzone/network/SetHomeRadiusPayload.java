package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetHomeRadiusPayload(int entityId, int radius) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetHomeRadiusPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetHomeRadiusPayload::write, SetHomeRadiusPayload::new);
    public static final CustomPacketPayload.Type<SetHomeRadiusPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_home_radius"));

    private SetHomeRadiusPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.radius);
    }

    @Override
    public CustomPacketPayload.Type<SetHomeRadiusPayload> type() {
        return TYPE;
    }
}
