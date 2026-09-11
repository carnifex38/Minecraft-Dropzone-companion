package com.dorosz.dropzone.network;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetFormationSlotPayload(UUID companionId, int col, int row) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetFormationSlotPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetFormationSlotPayload::write, SetFormationSlotPayload::new);
    public static final CustomPacketPayload.Type<SetFormationSlotPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_formation_slot"));

    private SetFormationSlotPayload(FriendlyByteBuf buffer) {
        this(buffer.readUUID(), buffer.readVarInt(), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(this.companionId);
        buffer.writeVarInt(this.col);
        buffer.writeVarInt(this.row);
    }

    @Override
    public CustomPacketPayload.Type<SetFormationSlotPayload> type() {
        return TYPE;
    }
}
