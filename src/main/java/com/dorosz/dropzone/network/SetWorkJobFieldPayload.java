package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobFieldPayload(int entityId, WorkJob job, int fieldIndex) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobFieldPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobFieldPayload::write, SetWorkJobFieldPayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobFieldPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_field"));

    private SetWorkJobFieldPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
        buffer.writeVarInt(this.fieldIndex);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobFieldPayload> type() {
        return TYPE;
    }
}
