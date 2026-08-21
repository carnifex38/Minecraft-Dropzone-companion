package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player picks an option in CompanionModeScreen. Server
 * validates the sender actually owns the target entity before applying anything - see
 * Dropzone.registerPayloads().
 */
public record SetCompanionModePayload(int entityId, CompanionMode mode) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionModePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionModePayload::write, SetCompanionModePayload::new);
    public static final CustomPacketPayload.Type<SetCompanionModePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_mode"));

    private SetCompanionModePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(CompanionMode.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.mode);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionModePayload> type() {
        return TYPE;
    }
}
