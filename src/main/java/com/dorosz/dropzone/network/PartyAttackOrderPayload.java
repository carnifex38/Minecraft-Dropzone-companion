package com.dorosz.dropzone.network;

import java.util.List;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PartyAttackOrderPayload(List<Integer> entityIds, int victimEntityId) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, PartyAttackOrderPayload> STREAM_CODEC =
            CustomPacketPayload.codec(PartyAttackOrderPayload::write, PartyAttackOrderPayload::new);
    public static final CustomPacketPayload.Type<PartyAttackOrderPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "party_attack_order"));

    public PartyAttackOrderPayload {
        entityIds = List.copyOf(entityIds);
    }

    private PartyAttackOrderPayload(FriendlyByteBuf buffer) {
        this(PartyOrderPayload.readEntityIds(buffer), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        PartyOrderPayload.writeEntityIds(buffer, this.entityIds);
        buffer.writeVarInt(this.victimEntityId);
    }

    @Override
    public CustomPacketPayload.Type<PartyAttackOrderPayload> type() {
        return TYPE;
    }
}
