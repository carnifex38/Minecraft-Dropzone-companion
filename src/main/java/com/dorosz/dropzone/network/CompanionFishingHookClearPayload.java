package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionFishingHookClearPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionFishingHookClearPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionFishingHookClearPayload::write, CompanionFishingHookClearPayload::new);

    public static final CustomPacketPayload.Type<CompanionFishingHookClearPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "fishing_hook_clear"));

    private CompanionFishingHookClearPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<CompanionFishingHookClearPayload> type() {
        return TYPE;
    }
}
