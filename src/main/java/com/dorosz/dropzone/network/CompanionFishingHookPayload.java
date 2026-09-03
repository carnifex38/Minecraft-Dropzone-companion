package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionFishingHookPayload(int entityId, double x, double y, double z) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionFishingHookPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionFishingHookPayload::write, CompanionFishingHookPayload::new);

    public static final CustomPacketPayload.Type<CompanionFishingHookPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "fishing_hook"));

    private CompanionFishingHookPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeDouble(this.x);
        buffer.writeDouble(this.y);
        buffer.writeDouble(this.z);
    }

    @Override
    public CustomPacketPayload.Type<CompanionFishingHookPayload> type() {
        return TYPE;
    }
}
