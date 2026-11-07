package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionScreenPresencePayload(int entityId, boolean open) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionScreenPresencePayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionScreenPresencePayload::write, CompanionScreenPresencePayload::new);
    public static final CustomPacketPayload.Type<CompanionScreenPresencePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion_screen_presence"));

    private CompanionScreenPresencePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.open);
    }

    @Override
    public CustomPacketPayload.Type<CompanionScreenPresencePayload> type() {
        return TYPE;
    }
}
