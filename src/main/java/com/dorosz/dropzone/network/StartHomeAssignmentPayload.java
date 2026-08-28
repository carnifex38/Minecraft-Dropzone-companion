package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record StartHomeAssignmentPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, StartHomeAssignmentPayload> STREAM_CODEC =
            CustomPacketPayload.codec(StartHomeAssignmentPayload::write, StartHomeAssignmentPayload::new);
    public static final CustomPacketPayload.Type<StartHomeAssignmentPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "start_home_assignment"));

    private StartHomeAssignmentPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<StartHomeAssignmentPayload> type() {
        return TYPE;
    }
}
