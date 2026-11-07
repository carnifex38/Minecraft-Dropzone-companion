package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionAccessoryRenderPayload(int entityId, String slotId, int index, boolean visible) implements CustomPacketPayload {
    private static final int MAX_SLOT_ID_LENGTH = 64;

    public static final StreamCodec<FriendlyByteBuf, SetCompanionAccessoryRenderPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionAccessoryRenderPayload::write, SetCompanionAccessoryRenderPayload::new);
    public static final CustomPacketPayload.Type<SetCompanionAccessoryRenderPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_accessory_render"));

    private SetCompanionAccessoryRenderPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(MAX_SLOT_ID_LENGTH), buffer.readVarInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.slotId, MAX_SLOT_ID_LENGTH);
        buffer.writeVarInt(this.index);
        buffer.writeBoolean(this.visible);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionAccessoryRenderPayload> type() {
        return TYPE;
    }
}
