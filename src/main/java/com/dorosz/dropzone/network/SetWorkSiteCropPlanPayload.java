package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.worksite.FieldCropPlan;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteCropPlanPayload(BlockPos pos, FieldCropPlan plan) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteCropPlanPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteCropPlanPayload::write, SetWorkSiteCropPlanPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteCropPlanPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_crop_plan"));

    private SetWorkSiteCropPlanPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), FieldCropPlan.read(buffer));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        this.plan.write(buffer);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteCropPlanPayload> type() {
        return TYPE;
    }
}
