package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetJobTimerPayload(int entityId, int ticks) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetJobTimerPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetJobTimerPayload::write, SetJobTimerPayload::new);
    public static final CustomPacketPayload.Type<SetJobTimerPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_job_timer"));

    private SetJobTimerPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.ticks);
    }

    @Override
    public CustomPacketPayload.Type<SetJobTimerPayload> type() {
        return TYPE;
    }
}
