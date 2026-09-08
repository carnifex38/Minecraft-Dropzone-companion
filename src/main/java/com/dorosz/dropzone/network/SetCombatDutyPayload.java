package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatDuty;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCombatDutyPayload(int entityId, CombatDuty duty, boolean enabled) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCombatDutyPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCombatDutyPayload::write, SetCombatDutyPayload::new);
    public static final CustomPacketPayload.Type<SetCombatDutyPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_combat_duty"));

    private SetCombatDutyPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(CombatDuty.class), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.duty);
        buffer.writeBoolean(this.enabled);
    }

    @Override
    public CustomPacketPayload.Type<SetCombatDutyPayload> type() {
        return TYPE;
    }
}
