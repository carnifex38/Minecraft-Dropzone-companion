package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetSkinUrlSlimPayload(int entityId, boolean slim) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetSkinUrlSlimPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetSkinUrlSlimPayload::write, SetSkinUrlSlimPayload::new);
    public static final CustomPacketPayload.Type<SetSkinUrlSlimPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_skin_url_slim"));

    private SetSkinUrlSlimPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.slim);
    }

    @Override
    public CustomPacketPayload.Type<SetSkinUrlSlimPayload> type() {
        return TYPE;
    }
}
