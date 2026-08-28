package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionNamePayload(int entityId, String name) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionNamePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionNamePayload::write, SetCompanionNamePayload::new);
    public static final CustomPacketPayload.Type<SetCompanionNamePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_name"));

    private SetCompanionNamePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(CompanionEntity.MAX_NAME_LENGTH));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.name, CompanionEntity.MAX_NAME_LENGTH);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionNamePayload> type() {
        return TYPE;
    }
}
