package com.dorosz.dropzone.network;

import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkJobOrderPayload(int entityId, List<WorkJob> order) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkJobOrderPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkJobOrderPayload::write, SetWorkJobOrderPayload::new);
    public static final CustomPacketPayload.Type<SetWorkJobOrderPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_job_order"));

    private SetWorkJobOrderPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readList(buf -> buf.readEnum(WorkJob.class)));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeCollection(this.order, (buf, job) -> buf.writeEnum(job));
    }

    @Override
    public CustomPacketPayload.Type<SetWorkJobOrderPayload> type() {
        return TYPE;
    }
}
