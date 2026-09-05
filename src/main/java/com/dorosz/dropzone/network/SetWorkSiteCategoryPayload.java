package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.WorkSiteKind;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteCategoryPayload(BlockPos pos, WorkJob category, WorkSiteKind kind) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteCategoryPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteCategoryPayload::write, SetWorkSiteCategoryPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteCategoryPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_category"));

    private SetWorkSiteCategoryPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readEnum(WorkJob.class), buffer.readEnum(WorkSiteKind.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeEnum(this.category);
        buffer.writeEnum(this.kind);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteCategoryPayload> type() {
        return TYPE;
    }
}
