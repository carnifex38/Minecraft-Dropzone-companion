package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteCraftingBillsPayload(BlockPos pos, String encodedBills) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteCraftingBillsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteCraftingBillsPayload::write, SetWorkSiteCraftingBillsPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteCraftingBillsPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_crafting_bills"));

    private SetWorkSiteCraftingBillsPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readUtf());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeUtf(this.encodedBills);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteCraftingBillsPayload> type() {
        return TYPE;
    }
}
