package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.Attentiveness;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetAttentivenessPayload(int entityId, Attentiveness attentiveness) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetAttentivenessPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetAttentivenessPayload::write, SetAttentivenessPayload::new);
    public static final CustomPacketPayload.Type<SetAttentivenessPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_attentiveness"));

    private SetAttentivenessPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(Attentiveness.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.attentiveness);
    }

    @Override
    public CustomPacketPayload.Type<SetAttentivenessPayload> type() {
        return TYPE;
    }
}
