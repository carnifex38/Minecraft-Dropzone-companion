package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionPassive;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetPassivePayload(int entityId, CompanionPassive passive) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetPassivePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetPassivePayload::write, SetPassivePayload::new);
    public static final CustomPacketPayload.Type<SetPassivePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_passive"));

    private SetPassivePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(CompanionPassive.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.passive);
    }

    @Override
    public CustomPacketPayload.Type<SetPassivePayload> type() {
        return TYPE;
    }
}
