package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteMarkerRulesPayload(
        BlockPos pos,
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
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteMarkerRulesPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteMarkerRulesPayload::write, SetWorkSiteMarkerRulesPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteMarkerRulesPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_marker_rules"));

    private SetWorkSiteMarkerRulesPayload(FriendlyByteBuf buffer) {
        this(
                buffer.readBlockPos(), buffer.readEnum(WorkSiteMarkerData.MiningStrategy.class),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()
        );
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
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
    public CustomPacketPayload.Type<SetWorkSiteMarkerRulesPayload> type() {
        return TYPE;
    }
}
