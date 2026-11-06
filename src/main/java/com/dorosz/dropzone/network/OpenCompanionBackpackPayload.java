package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenCompanionBackpackPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, OpenCompanionBackpackPayload> STREAM_CODEC =
            CustomPacketPayload.codec(OpenCompanionBackpackPayload::write, OpenCompanionBackpackPayload::new);
    public static final CustomPacketPayload.Type<OpenCompanionBackpackPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "open_companion_backpack"));

    private OpenCompanionBackpackPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<OpenCompanionBackpackPayload> type() {
        return TYPE;
    }
}
