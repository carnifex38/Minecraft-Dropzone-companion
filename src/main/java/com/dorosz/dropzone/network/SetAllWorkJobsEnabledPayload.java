package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetAllWorkJobsEnabledPayload(int entityId, boolean enabled) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetAllWorkJobsEnabledPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetAllWorkJobsEnabledPayload::write, SetAllWorkJobsEnabledPayload::new);
    public static final CustomPacketPayload.Type<SetAllWorkJobsEnabledPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_all_work_jobs_enabled"));

    private SetAllWorkJobsEnabledPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.enabled);
    }

    @Override
    public CustomPacketPayload.Type<SetAllWorkJobsEnabledPayload> type() {
        return TYPE;
    }
}
