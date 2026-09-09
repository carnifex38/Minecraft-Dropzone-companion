package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionPersonalityPayload(int entityId, String personalityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionPersonalityPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionPersonalityPayload::write, SetCompanionPersonalityPayload::new);
    public static final CustomPacketPayload.Type<SetCompanionPersonalityPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_personality"));

    private SetCompanionPersonalityPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(CompanionEntity.MAX_PERSONALITY_ID_LENGTH));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.personalityId, CompanionEntity.MAX_PERSONALITY_ID_LENGTH);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionPersonalityPayload> type() {
        return TYPE;
    }
}
