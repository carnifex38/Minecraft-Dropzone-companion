package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player clicks "Return to Home" in the Home Base tab
 * (CompanionScreen) - M2, Smart Dismissal. The server-side handler calls
 * companion.requestDismissal(), which CompanionDismissalGoal.canUse() picks up on its own next
 * evaluation. Mirrors StartHomeAssignmentPayload's exact record/StreamCodec/Type shape.
 */
public record RequestDismissalPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, RequestDismissalPayload> STREAM_CODEC =
            CustomPacketPayload.codec(RequestDismissalPayload::write, RequestDismissalPayload::new);
    public static final CustomPacketPayload.Type<RequestDismissalPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "request_dismissal"));

    private RequestDismissalPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<RequestDismissalPayload> type() {
        return TYPE;
    }
}
