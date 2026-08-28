package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.TetherDistance;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetTetherDistancePayload(int entityId, TetherDistance value) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetTetherDistancePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetTetherDistancePayload::write, SetTetherDistancePayload::new);
    public static final CustomPacketPayload.Type<SetTetherDistancePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_tether_distance"));

    private SetTetherDistancePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(TetherDistance.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.value);
    }

    @Override
    public CustomPacketPayload.Type<SetTetherDistancePayload> type() {
        return TYPE;
    }
}
