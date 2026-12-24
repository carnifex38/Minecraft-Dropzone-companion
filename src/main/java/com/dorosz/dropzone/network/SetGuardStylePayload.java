package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.GuardStyle;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetGuardStylePayload(int entityId, GuardStyle style) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetGuardStylePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetGuardStylePayload::write, SetGuardStylePayload::new);
    public static final CustomPacketPayload.Type<SetGuardStylePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_guard_style"));

    private SetGuardStylePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(GuardStyle.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.style);
    }

    @Override
    public CustomPacketPayload.Type<SetGuardStylePayload> type() {
        return TYPE;
    }
}
