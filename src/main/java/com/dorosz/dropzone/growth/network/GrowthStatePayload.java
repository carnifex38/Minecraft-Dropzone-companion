package com.dorosz.dropzone.growth.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.growth.data.TreeDefinition;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GrowthStatePayload(int entityId, int combatXp, int bondPoints, String treeId, List<Pick> picks, String keepsakeItem) implements CustomPacketPayload {
    public record Pick(String trackId, int tierIndex, String perkId) {}

    public static final int MAX_PICKS = 256;

    public static final StreamCodec<FriendlyByteBuf, GrowthStatePayload> STREAM_CODEC =
            CustomPacketPayload.codec(GrowthStatePayload::write, GrowthStatePayload::read);
    public static final CustomPacketPayload.Type<GrowthStatePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "growth_state"));

    public GrowthStatePayload {
        picks = List.copyOf(picks);
    }

    private static GrowthStatePayload read(FriendlyByteBuf buffer) {
        int entityId = buffer.readVarInt();
        int combatXp = buffer.readVarInt();
        int bondPoints = buffer.readVarInt();
        String treeId = buffer.readUtf(TreeDefinition.MAX_ID_LENGTH);
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_PICKS) {
            throw new io.netty.handler.codec.DecoderException("Growth state lists " + count + " picks");
        }
        List<Pick> picks = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            picks.add(new Pick(
                    buffer.readUtf(GrowthDefinitionsPayload.MAX_ID_LENGTH),
                    buffer.readVarInt(),
                    buffer.readUtf(GrowthDefinitionsPayload.MAX_ID_LENGTH)
            ));
        }
        String keepsakeItem = buffer.readUtf(GrowthDefinitionsPayload.MAX_ID_LENGTH);
        return new GrowthStatePayload(entityId, combatXp, bondPoints, treeId, picks, keepsakeItem);
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entityId);
        buffer.writeVarInt(this.combatXp);
        buffer.writeVarInt(this.bondPoints);
        buffer.writeUtf(this.treeId, TreeDefinition.MAX_ID_LENGTH);
        buffer.writeVarInt(this.picks.size());
        for (Pick pick : this.picks) {
            buffer.writeUtf(pick.trackId(), GrowthDefinitionsPayload.MAX_ID_LENGTH);
            buffer.writeVarInt(pick.tierIndex());
            buffer.writeUtf(pick.perkId(), GrowthDefinitionsPayload.MAX_ID_LENGTH);
        }
        buffer.writeUtf(this.keepsakeItem, GrowthDefinitionsPayload.MAX_ID_LENGTH);
    }

    @Override
    public CustomPacketPayload.Type<GrowthStatePayload> type() {
        return TYPE;
    }
}
