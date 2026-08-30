package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionMiningDebugPayload(int entityId, BlockPos targetPos, boolean stuck) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionMiningDebugPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionMiningDebugPayload::write, CompanionMiningDebugPayload::new);

    public static final CustomPacketPayload.Type<CompanionMiningDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_mining"));

    private CompanionMiningDebugPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBlockPos(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBlockPos(this.targetPos);
        buffer.writeBoolean(this.stuck);
    }

    @Override
    public CustomPacketPayload.Type<CompanionMiningDebugPayload> type() {
        return TYPE;
    }
}
