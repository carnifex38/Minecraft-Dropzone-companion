package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Sent client -&gt; server when the player toggles one of the "Hide" checkboxes next to a
 * companion armor slot in CompanionInventoryScreen - purely visual, see
 * CompanionEntity.isArmorHidden()'s own doc comment. Mirrors SetHomeDutyPayload's exact
 * record/StreamCodec/Type shape (an enum + a boolean), just swapping HomeDuty for EquipmentSlot.
 */
public record SetArmorVisibilityPayload(int entityId, EquipmentSlot slot, boolean hidden) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetArmorVisibilityPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetArmorVisibilityPayload::write, SetArmorVisibilityPayload::new);
    public static final CustomPacketPayload.Type<SetArmorVisibilityPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_armor_visibility"));

    private SetArmorVisibilityPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(EquipmentSlot.class), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.slot);
        buffer.writeBoolean(this.hidden);
    }

    @Override
    public CustomPacketPayload.Type<SetArmorVisibilityPayload> type() {
        return TYPE;
    }
}
