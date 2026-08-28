package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWanderRadiusPayload(int entityId, int radius) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWanderRadiusPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWanderRadiusPayload::write, SetWanderRadiusPayload::new);
    public static final CustomPacketPayload.Type<SetWanderRadiusPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_wander_radius"));

    private SetWanderRadiusPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.radius);
    }

    @Override
    public CustomPacketPayload.Type<SetWanderRadiusPayload> type() {
        return TYPE;
    }
}
