package com.dorosz.dropzone.growth.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ResetGrowthPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, ResetGrowthPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ResetGrowthPayload::write, ResetGrowthPayload::new);
    public static final CustomPacketPayload.Type<ResetGrowthPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reset_growth"));

    private ResetGrowthPayload(FriendlyByteBuf buffer) {
        this(buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<ResetGrowthPayload> type() {
        return TYPE;
    }
}
