package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player drags the Home Radius slider in the Home Base tab
 * (CompanionScreen) - one send per value change, matching real vanilla options sliders' own
 * "apply immediately on drag" convention rather than batching/debouncing. The server-side handler
 * clamps 8-64 again itself (CompanionEntity.setHomeRadius() already does this) rather than
 * trusting the client's own clamped range. Mirrors SetCombatStancePayload's exact
 * record/StreamCodec/Type shape.
 */
public record SetHomeRadiusPayload(int entityId, int radius) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetHomeRadiusPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetHomeRadiusPayload::write, SetHomeRadiusPayload::new);
    public static final CustomPacketPayload.Type<SetHomeRadiusPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_home_radius"));

    private SetHomeRadiusPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeInt(this.radius);
    }

    @Override
    public CustomPacketPayload.Type<SetHomeRadiusPayload> type() {
        return TYPE;
    }
}
