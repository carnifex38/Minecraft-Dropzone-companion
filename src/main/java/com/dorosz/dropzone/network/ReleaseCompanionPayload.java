package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ReleaseCompanionPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, ReleaseCompanionPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ReleaseCompanionPayload::write, ReleaseCompanionPayload::new);
    public static final CustomPacketPayload.Type<ReleaseCompanionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "release_companion"));

    private ReleaseCompanionPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<ReleaseCompanionPayload> type() {
        return TYPE;
    }
}
