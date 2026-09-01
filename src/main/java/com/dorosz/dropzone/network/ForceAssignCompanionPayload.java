package com.dorosz.dropzone.network;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ForceAssignCompanionPayload(UUID companionId, BlockPos pos) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, ForceAssignCompanionPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ForceAssignCompanionPayload::write, ForceAssignCompanionPayload::new);
    public static final CustomPacketPayload.Type<ForceAssignCompanionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "force_assign_companion"));

    private ForceAssignCompanionPayload(FriendlyByteBuf buffer) {
        this(buffer.readUUID(), buffer.readBlockPos());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(this.companionId);
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public CustomPacketPayload.Type<ForceAssignCompanionPayload> type() {
        return TYPE;
    }
}
