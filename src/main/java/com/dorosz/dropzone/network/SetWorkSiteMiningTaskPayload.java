package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteMiningTaskPayload(BlockPos pos, WorkSiteJobType miningTask) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteMiningTaskPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteMiningTaskPayload::write, SetWorkSiteMiningTaskPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteMiningTaskPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_mining_task"));

    private SetWorkSiteMiningTaskPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readEnum(WorkSiteJobType.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeEnum(this.miningTask);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteMiningTaskPayload> type() {
        return TYPE;
    }
}
