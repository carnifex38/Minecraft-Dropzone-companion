package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionSkinUrlPayload(int entityId, String skinUrl) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionSkinUrlPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionSkinUrlPayload::write, SetCompanionSkinUrlPayload::new);
    public static final CustomPacketPayload.Type<SetCompanionSkinUrlPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_skin_url"));

    private SetCompanionSkinUrlPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(CompanionEntity.MAX_SKIN_URL_LENGTH));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.skinUrl, CompanionEntity.MAX_SKIN_URL_LENGTH);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionSkinUrlPayload> type() {
        return TYPE;
    }
}
