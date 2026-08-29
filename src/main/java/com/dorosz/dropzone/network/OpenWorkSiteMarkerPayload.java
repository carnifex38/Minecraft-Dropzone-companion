package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenWorkSiteMarkerPayload(
        BlockPos pos,
        WorkJob job,
        WorkSiteMarkerData.MiningStrategy strategy,
        int boreWidth,
        int boreHeight,
        int maxDistance,
        boolean invertDirection,
        int totalBranches,
        int branchFloors,
        int branchLength,
        int quarryDepth
) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, OpenWorkSiteMarkerPayload> STREAM_CODEC =
            CustomPacketPayload.codec(OpenWorkSiteMarkerPayload::write, OpenWorkSiteMarkerPayload::new);
    public static final CustomPacketPayload.Type<OpenWorkSiteMarkerPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "open_work_site_marker"));

    public static OpenWorkSiteMarkerPayload of(BlockPos pos, WorkSiteMarkerData data) {
        WorkSiteMarkerData.MiningRules rules = data.miningRules();
        return new OpenWorkSiteMarkerPayload(
                pos, data.job(), rules.strategy(), rules.boreWidth(), rules.boreHeight(), rules.maxDistance(), rules.invertDirection(),
                rules.totalBranches(), rules.branchFloors(), rules.branchLength(), rules.quarryDepth()
        );
    }

    private OpenWorkSiteMarkerPayload(FriendlyByteBuf buffer) {
        this(
                buffer.readBlockPos(), buffer.readEnum(WorkJob.class), buffer.readEnum(WorkSiteMarkerData.MiningStrategy.class),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()
        );
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeEnum(this.job);
        buffer.writeEnum(this.strategy);
        buffer.writeVarInt(this.boreWidth);
        buffer.writeVarInt(this.boreHeight);
        buffer.writeVarInt(this.maxDistance);
        buffer.writeBoolean(this.invertDirection);
        buffer.writeVarInt(this.totalBranches);
        buffer.writeVarInt(this.branchFloors);
        buffer.writeVarInt(this.branchLength);
        buffer.writeVarInt(this.quarryDepth);
    }

    @Override
    public CustomPacketPayload.Type<OpenWorkSiteMarkerPayload> type() {
        return TYPE;
    }
}
