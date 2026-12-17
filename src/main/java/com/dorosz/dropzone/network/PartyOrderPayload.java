package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PartyOrderKind;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PartyOrderPayload(List<Integer> entityIds, PartyOrderKind kind) implements CustomPacketPayload {
    public static final int MAX_TARGETS = CompanionParty.MAX_FOLLOWERS;
    public static final StreamCodec<FriendlyByteBuf, PartyOrderPayload> STREAM_CODEC =
            CustomPacketPayload.codec(PartyOrderPayload::write, PartyOrderPayload::new);
    public static final CustomPacketPayload.Type<PartyOrderPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "party_order"));

    public PartyOrderPayload {
        entityIds = List.copyOf(entityIds);
    }

    private PartyOrderPayload(FriendlyByteBuf buffer) {
        this(readEntityIds(buffer), buffer.readEnum(PartyOrderKind.class));
    }

    private static List<Integer> readEntityIds(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_TARGETS) {
            throw new DecoderException("A party order may name at most " + MAX_TARGETS + " companions, got " + count);
        }
        List<Integer> entityIds = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            entityIds.add(buffer.readVarInt());
        }
        return entityIds;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entityIds.size());
        for (int entityId : this.entityIds) {
            buffer.writeVarInt(entityId);
        }
        buffer.writeEnum(this.kind);
    }

    @Override
    public CustomPacketPayload.Type<PartyOrderPayload> type() {
        return TYPE;
    }
}
