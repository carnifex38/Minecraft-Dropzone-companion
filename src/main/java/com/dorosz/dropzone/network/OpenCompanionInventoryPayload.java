package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player clicks the Inventory tab in CompanionScreen. Unlike
 * SetCompanionModePayload/SetCombatStancePayload (which mutate synced entity data directly),
 * this one asks the server to open a real vanilla container menu - opening a menu is
 * inherently server-authoritative (ServerPlayer.openMenu sends the ClientboundOpenScreenPacket
 * itself), so there's no client-side equivalent of "just push a Screen" the way the mode/
 * stance dialogue works. Mirrors the other two payloads' exact record/StreamCodec/Type shape.
 */
public record OpenCompanionInventoryPayload(int entityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, OpenCompanionInventoryPayload> STREAM_CODEC =
            CustomPacketPayload.codec(OpenCompanionInventoryPayload::write, OpenCompanionInventoryPayload::new);
    public static final CustomPacketPayload.Type<OpenCompanionInventoryPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "open_companion_inventory"));

    private OpenCompanionInventoryPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
    }

    @Override
    public CustomPacketPayload.Type<OpenCompanionInventoryPayload> type() {
        return TYPE;
    }
}
