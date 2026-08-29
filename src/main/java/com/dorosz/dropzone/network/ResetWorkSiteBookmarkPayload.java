package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ResetWorkSiteBookmarkPayload(int entityId, WorkJob job) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, ResetWorkSiteBookmarkPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ResetWorkSiteBookmarkPayload::write, ResetWorkSiteBookmarkPayload::new);
    public static final CustomPacketPayload.Type<ResetWorkSiteBookmarkPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reset_work_site_bookmark"));

    private ResetWorkSiteBookmarkPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
    }

    @Override
    public CustomPacketPayload.Type<ResetWorkSiteBookmarkPayload> type() {
        return TYPE;
    }
}
