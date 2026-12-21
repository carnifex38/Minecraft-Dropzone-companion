package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SortStorehousePayload(BlockPos pos) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SortStorehousePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SortStorehousePayload::write, SortStorehousePayload::new);
    public static final CustomPacketPayload.Type<SortStorehousePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "sort_storehouse"));

    private SortStorehousePayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public CustomPacketPayload.Type<SortStorehousePayload> type() {
        return TYPE;
    }
}
