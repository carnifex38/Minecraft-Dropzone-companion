package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -&gt; server when the player confirms "Release Companion" in the Behavior tab
 * (CompanionScreen) - the two-click arm/confirm gate lives entirely client-side (CompanionScreen's
 * own releaseArmed field), so this payload only ever fires once, on the real confirming click.
 * The server-side handler calls companion.release() directly. Mirrors RequestDismissalPayload's
 * exact record/StreamCodec/Type shape.
 */
public record ReleaseCompanionPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, ReleaseCompanionPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ReleaseCompanionPayload::write, ReleaseCompanionPayload::new);
    public static final CustomPacketPayload.Type<ReleaseCompanionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "release_companion"));

    private ReleaseCompanionPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<ReleaseCompanionPayload> type() {
        return TYPE;
    }
}
