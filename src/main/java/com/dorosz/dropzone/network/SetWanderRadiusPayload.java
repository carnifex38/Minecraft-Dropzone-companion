package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -&gt; server when the player drags the Wander Radius slider in the Behavior tab
 * (CompanionScreen) - one send per value change, matching real vanilla options sliders' own
 * "apply immediately on drag" convention. The server-side handler clamps again itself
 * (CompanionEntity.setWanderRadius() already does this) rather than trusting the client's own
 * clamped range. Mirrors SetHomeRadiusPayload's exact record/StreamCodec/Type shape.
 */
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
