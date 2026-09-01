package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.worksite.WorkSiteIntField;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteIntFieldPayload(BlockPos pos, WorkSiteIntField field, int value) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteIntFieldPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteIntFieldPayload::write, SetWorkSiteIntFieldPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteIntFieldPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_int_field"));

    private SetWorkSiteIntFieldPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readEnum(WorkSiteIntField.class), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeEnum(this.field);
        buffer.writeVarInt(this.value);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteIntFieldPayload> type() {
        return TYPE;
    }
}
