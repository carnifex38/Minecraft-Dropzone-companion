package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionPathDebugClearPayload(int entityId) implements CustomPacketPayload {
    public static final int ALL_ENTITIES = -1;

    public static final StreamCodec<FriendlyByteBuf, CompanionPathDebugClearPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionPathDebugClearPayload::write, CompanionPathDebugClearPayload::new);

    public static final CustomPacketPayload.Type<CompanionPathDebugClearPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_path_clear"));

    private CompanionPathDebugClearPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<CompanionPathDebugClearPayload> type() {
        return TYPE;
    }
}
