package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkRadiusPayload(int entityId, int radius) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkRadiusPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkRadiusPayload::write, SetWorkRadiusPayload::new);
    public static final CustomPacketPayload.Type<SetWorkRadiusPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_radius"));

    private SetWorkRadiusPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.radius);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkRadiusPayload> type() {
        return TYPE;
    }
}
