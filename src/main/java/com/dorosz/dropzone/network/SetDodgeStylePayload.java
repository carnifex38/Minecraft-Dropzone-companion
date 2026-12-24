package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.DodgeStyle;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetDodgeStylePayload(int entityId, DodgeStyle style) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetDodgeStylePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetDodgeStylePayload::write, SetDodgeStylePayload::new);
    public static final CustomPacketPayload.Type<SetDodgeStylePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_dodge_style"));

    private SetDodgeStylePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(DodgeStyle.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.style);
    }

    @Override
    public CustomPacketPayload.Type<SetDodgeStylePayload> type() {
        return TYPE;
    }
}
