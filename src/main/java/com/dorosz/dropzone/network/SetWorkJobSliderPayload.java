package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobSliderPayload(int entityId, WorkJob job, int sliderIndex, int stepIndex) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobSliderPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobSliderPayload::write, SetWorkJobSliderPayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobSliderPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_slider"));

    private SetWorkJobSliderPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class), buffer.readVarInt(), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
        buffer.writeVarInt(this.sliderIndex);
        buffer.writeVarInt(this.stepIndex);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobSliderPayload> type() {
        return TYPE;
    }
}
