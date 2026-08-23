package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.HomeDuty;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player clicks one of the three duty toggle buttons (Defend
 * Home / Crop Farming / Animal Gathering) in the Home Base tab (CompanionScreen). Mirrors
 * SetCombatStancePayload's exact record/StreamCodec/Type shape.
 */
public record SetHomeDutyPayload(int entityId, HomeDuty duty, boolean enabled) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetHomeDutyPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetHomeDutyPayload::write, SetHomeDutyPayload::new);
    public static final CustomPacketPayload.Type<SetHomeDutyPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_home_duty"));

    private SetHomeDutyPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(HomeDuty.class), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.duty);
        buffer.writeBoolean(this.enabled);
    }

    @Override
    public CustomPacketPayload.Type<SetHomeDutyPayload> type() {
        return TYPE;
    }
}
