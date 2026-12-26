package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.interaction.InteractionStyle;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetInteractionStylePayload(InteractionStyle style) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetInteractionStylePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetInteractionStylePayload::write, SetInteractionStylePayload::new);
    public static final CustomPacketPayload.Type<SetInteractionStylePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_interaction_style"));

    private SetInteractionStylePayload(FriendlyByteBuf buffer) {
        this(buffer.readEnum(InteractionStyle.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(this.style);
    }

    @Override
    public CustomPacketPayload.Type<SetInteractionStylePayload> type() {
        return TYPE;
    }
}
