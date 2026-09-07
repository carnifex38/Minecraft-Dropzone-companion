package com.dorosz.dropzone.network;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SummonCompanionPayload(UUID companionId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SummonCompanionPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SummonCompanionPayload::write, SummonCompanionPayload::new);
    public static final CustomPacketPayload.Type<SummonCompanionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "summon_companion"));

    private SummonCompanionPayload(FriendlyByteBuf buffer) {
        this(buffer.readUUID());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(this.companionId);
    }

    @Override
    public CustomPacketPayload.Type<SummonCompanionPayload> type() {
        return TYPE;
    }
}
