package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionSkinPayload(int entityId, String skinId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionSkinPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionSkinPayload::write, SetCompanionSkinPayload::new);
    public static final CustomPacketPayload.Type<SetCompanionSkinPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_skin"));

    private SetCompanionSkinPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(CompanionEntity.MAX_SKIN_ID_LENGTH));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.skinId, CompanionEntity.MAX_SKIN_ID_LENGTH);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionSkinPayload> type() {
        return TYPE;
    }
}
