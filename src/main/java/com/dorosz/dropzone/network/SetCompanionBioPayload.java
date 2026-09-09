package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionBioPayload(int entityId, String bio) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionBioPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionBioPayload::write, SetCompanionBioPayload::new);
    public static final CustomPacketPayload.Type<SetCompanionBioPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_bio"));

    private SetCompanionBioPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(CompanionEntity.MAX_BIO_LENGTH));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.bio, CompanionEntity.MAX_BIO_LENGTH);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionBioPayload> type() {
        return TYPE;
    }
}
