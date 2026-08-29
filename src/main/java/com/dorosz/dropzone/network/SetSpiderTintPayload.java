package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetSpiderTintPayload(int entityId, int tint) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetSpiderTintPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetSpiderTintPayload::write, SetSpiderTintPayload::new);
    public static final CustomPacketPayload.Type<SetSpiderTintPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_spider_tint"));

    private SetSpiderTintPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.tint);
    }

    @Override
    public CustomPacketPayload.Type<SetSpiderTintPayload> type() {
        return TYPE;
    }
}
