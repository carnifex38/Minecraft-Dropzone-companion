package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobItemPayload(
        int entityId, WorkJob job, boolean blacklist, ResourceLocation item, boolean added
) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobItemPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobItemPayload::write, SetWorkJobItemPayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobItemPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_item"));

    private SetWorkJobItemPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class), buffer.readBoolean(), buffer.readResourceLocation(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
        buffer.writeBoolean(this.blacklist);
        buffer.writeResourceLocation(this.item);
        buffer.writeBoolean(this.added);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobItemPayload> type() {
        return TYPE;
    }
}
