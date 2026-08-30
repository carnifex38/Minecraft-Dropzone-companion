package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetBreaksEnabledPayload(int entityId, boolean enabled) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetBreaksEnabledPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetBreaksEnabledPayload::write, SetBreaksEnabledPayload::new);
    public static final CustomPacketPayload.Type<SetBreaksEnabledPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_breaks_enabled"));

    private SetBreaksEnabledPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.enabled);
    }

    @Override
    public CustomPacketPayload.Type<SetBreaksEnabledPayload> type() {
        return TYPE;
    }
}
