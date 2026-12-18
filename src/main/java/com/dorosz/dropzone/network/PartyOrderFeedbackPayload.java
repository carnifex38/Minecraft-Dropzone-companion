package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.OreVein;
import com.dorosz.dropzone.homebase.PartyFeedbackKind;

import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PartyOrderFeedbackPayload(
        PartyFeedbackKind kind, List<Integer> companionIds, int targetEntityId, List<BlockPos> blocks
) implements CustomPacketPayload {
    public static final int NO_TARGET = -1;
    public static final int MAX_BLOCKS = OreVein.MAX_BLOCKS;
    public static final StreamCodec<FriendlyByteBuf, PartyOrderFeedbackPayload> STREAM_CODEC =
            CustomPacketPayload.codec(PartyOrderFeedbackPayload::write, PartyOrderFeedbackPayload::new);
    public static final CustomPacketPayload.Type<PartyOrderFeedbackPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "party_order_feedback"));

    public PartyOrderFeedbackPayload {
        companionIds = List.copyOf(companionIds);
        blocks = blocks.stream().map(BlockPos::immutable).toList();
    }

    private PartyOrderFeedbackPayload(FriendlyByteBuf buffer) {
        this(
                buffer.readEnum(PartyFeedbackKind.class),
                PartyOrderPayload.readEntityIds(buffer),
                buffer.readVarInt(),
                readBlocks(buffer)
        );
    }

    private static List<BlockPos> readBlocks(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_BLOCKS) {
            throw new DecoderException("Order feedback may mark at most " + MAX_BLOCKS + " blocks, got " + count);
        }
        List<BlockPos> blocks = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            blocks.add(buffer.readBlockPos());
        }
        return blocks;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(this.kind);
        PartyOrderPayload.writeEntityIds(buffer, this.companionIds);
        buffer.writeVarInt(this.targetEntityId);
        buffer.writeVarInt(this.blocks.size());
        for (BlockPos block : this.blocks) {
            buffer.writeBlockPos(block);
        }
    }

    @Override
    public CustomPacketPayload.Type<PartyOrderFeedbackPayload> type() {
        return TYPE;
    }
}
