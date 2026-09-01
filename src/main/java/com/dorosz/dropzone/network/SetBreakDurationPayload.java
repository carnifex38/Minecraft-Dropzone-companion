package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetBreakDurationPayload(int entityId, int ticks) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetBreakDurationPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetBreakDurationPayload::write, SetBreakDurationPayload::new);
    public static final CustomPacketPayload.Type<SetBreakDurationPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_break_duration"));

    private SetBreakDurationPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.ticks);
    }

    @Override
    public CustomPacketPayload.Type<SetBreakDurationPayload> type() {
        return TYPE;
    }
}
