package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteCropPayload(BlockPos pos, ResourceLocation cropId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteCropPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteCropPayload::write, SetWorkSiteCropPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteCropPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_crop"));

    private SetWorkSiteCropPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readResourceLocation());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeResourceLocation(this.cropId);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteCropPayload> type() {
        return TYPE;
    }
}
