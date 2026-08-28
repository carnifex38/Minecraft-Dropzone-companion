package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record StartWorkMarkerCreationPayload(int entityId, WorkJob job) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, StartWorkMarkerCreationPayload> STREAM_CODEC =
            CustomPacketPayload.codec(StartWorkMarkerCreationPayload::write, StartWorkMarkerCreationPayload::new);
    public static final CustomPacketPayload.Type<StartWorkMarkerCreationPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "start_work_marker_creation"));

    private StartWorkMarkerCreationPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(WorkJob.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.job);
    }

    @Override
    public CustomPacketPayload.Type<StartWorkMarkerCreationPayload> type() {
        return TYPE;
    }
}
