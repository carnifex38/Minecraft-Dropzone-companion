package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionMiningDebugClearPayload(int entityId) implements CustomPacketPayload {
    public static final int ALL_ENTITIES = -1;

    public static final StreamCodec<FriendlyByteBuf, CompanionMiningDebugClearPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionMiningDebugClearPayload::write, CompanionMiningDebugClearPayload::new);

    public static final CustomPacketPayload.Type<CompanionMiningDebugClearPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_mining_clear"));

    private CompanionMiningDebugClearPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<CompanionMiningDebugClearPayload> type() {
        return TYPE;
    }
}
