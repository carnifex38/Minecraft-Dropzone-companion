package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatStance;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -> server when the player picks a stance option in CompanionScreen. Server
 * validates the sender actually owns the target entity before applying anything - see
 * Dropzone.registerPayloads(). Mirrors SetCompanionModePayload exactly, just for the separate
 * CombatStance dimension instead of CompanionMode.
 */
public record SetCombatStancePayload(int entityId, CombatStance stance) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCombatStancePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCombatStancePayload::write, SetCombatStancePayload::new);
    public static final CustomPacketPayload.Type<SetCombatStancePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_combat_stance"));

    private SetCombatStancePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(CombatStance.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.stance);
    }

    @Override
    public CustomPacketPayload.Type<SetCombatStancePayload> type() {
        return TYPE;
    }
}
