package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobTierPayload(int entityId, WorkJob job, int tier) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobTierPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobTierPayload::write, SetWorkJobTierPayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobTierPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_tier"));

    private SetWorkJobTierPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
        buffer.writeVarInt(this.tier);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobTierPayload> type() {
        return TYPE;
    }
}
