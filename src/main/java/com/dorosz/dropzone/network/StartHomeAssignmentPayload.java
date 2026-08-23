package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player clicks "Set Home" in the Home Base tab (CompanionScreen).
 * Supersedes the original SetHomePositionPayload (instant-capture of the companion's own
 * position) - Peter asked for this to work the same shift-right-click way "Assign Base Chest"
 * already does instead. The server-side handler doesn't mutate the companion directly - it puts
 * the SENDING PLAYER into home-assignment mode (see homebase.PendingAssignmentState) so the next
 * shift-right-click on ANY block (handled by homebase.BlockAssignmentListener) is what actually
 * calls companion.setHomePos(...). Mirrors StartChestAssignmentPayload's exact
 * record/StreamCodec/Type shape.
 */
public record StartHomeAssignmentPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, StartHomeAssignmentPayload> STREAM_CODEC =
            CustomPacketPayload.codec(StartHomeAssignmentPayload::write, StartHomeAssignmentPayload::new);
    public static final CustomPacketPayload.Type<StartHomeAssignmentPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "start_home_assignment"));

    private StartHomeAssignmentPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<StartHomeAssignmentPayload> type() {
        return TYPE;
    }
}
