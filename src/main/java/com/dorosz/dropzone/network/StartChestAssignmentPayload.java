package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player clicks "Assign Base Chest" in the Home Base tab
 * (CompanionScreen). The server-side handler doesn't mutate the companion directly - it puts the
 * SENDING PLAYER into chest-assignment mode (see homebase.PendingAssignmentState) so the next
 * shift-right-click on a container block (handled by homebase.BlockAssignmentListener) is what
 * actually calls companion.setHomeChestPos(...). Mirrors SetCombatStancePayload's exact
 * record/StreamCodec/Type shape. See StartHomeAssignmentPayload for the sibling "Set Home"
 * payload - same shape, targets any block instead of requiring a container.
 */
public record StartChestAssignmentPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, StartChestAssignmentPayload> STREAM_CODEC =
            CustomPacketPayload.codec(StartChestAssignmentPayload::write, StartChestAssignmentPayload::new);
    public static final CustomPacketPayload.Type<StartChestAssignmentPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "start_chest_assignment"));

    private StartChestAssignmentPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<StartChestAssignmentPayload> type() {
        return TYPE;
    }
}
