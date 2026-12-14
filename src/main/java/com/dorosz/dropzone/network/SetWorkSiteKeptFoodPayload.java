package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteKeptFoodPayload(BlockPos pos, String encodedEntries) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteKeptFoodPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteKeptFoodPayload::write, SetWorkSiteKeptFoodPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteKeptFoodPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_kept_food"));

    private SetWorkSiteKeptFoodPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readUtf());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeUtf(this.encodedEntries);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteKeptFoodPayload> type() {
        return TYPE;
    }
}
