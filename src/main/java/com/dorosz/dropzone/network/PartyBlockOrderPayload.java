package com.dorosz.dropzone.network;

import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.homebase.PartyBlockOrderKind;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PartyBlockOrderPayload(List<Integer> entityIds, PartyBlockOrderKind kind, BlockPos pos) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, PartyBlockOrderPayload> STREAM_CODEC =
            CustomPacketPayload.codec(PartyBlockOrderPayload::write, PartyBlockOrderPayload::new);
    public static final CustomPacketPayload.Type<PartyBlockOrderPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "party_block_order"));

    public PartyBlockOrderPayload {
        entityIds = List.copyOf(entityIds);
        pos = pos.immutable();
    }

    private PartyBlockOrderPayload(FriendlyByteBuf buffer) {
        this(PartyOrderPayload.readEntityIds(buffer), buffer.readEnum(PartyBlockOrderKind.class), buffer.readBlockPos());
    }

    private void write(FriendlyByteBuf buffer) {
        PartyOrderPayload.writeEntityIds(buffer, this.entityIds);
        buffer.writeEnum(this.kind);
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public CustomPacketPayload.Type<PartyBlockOrderPayload> type() {
        return TYPE;
    }
}
