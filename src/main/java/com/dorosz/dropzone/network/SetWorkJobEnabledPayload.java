package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobEnabledPayload(int entityId, WorkJob job, boolean enabled) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobEnabledPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobEnabledPayload::write, SetWorkJobEnabledPayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobEnabledPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_enabled"));

    private SetWorkJobEnabledPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
        buffer.writeBoolean(this.enabled);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobEnabledPayload> type() {
        return TYPE;
    }
}
