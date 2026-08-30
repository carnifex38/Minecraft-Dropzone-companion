package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobTaskTogglePayload(int entityId, WorkJob job, int toggleIndex, boolean on) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobTaskTogglePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobTaskTogglePayload::write, SetWorkJobTaskTogglePayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobTaskTogglePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_task_toggle"));

    private SetWorkJobTaskTogglePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class), buffer.readVarInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
        buffer.writeVarInt(this.toggleIndex);
        buffer.writeBoolean(this.on);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobTaskTogglePayload> type() {
        return TYPE;
    }
}
