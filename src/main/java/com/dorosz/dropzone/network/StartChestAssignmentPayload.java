package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record StartChestAssignmentPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, StartChestAssignmentPayload> STREAM_CODEC =
            CustomPacketPayload.codec(StartChestAssignmentPayload::write, StartChestAssignmentPayload::new);
    public static final CustomPacketPayload.Type<StartChestAssignmentPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "start_chest_assignment"));

    private StartChestAssignmentPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<StartChestAssignmentPayload> type() {
        return TYPE;
    }
}
