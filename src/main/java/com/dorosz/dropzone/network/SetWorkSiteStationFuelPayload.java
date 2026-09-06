package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteStationFuelPayload(BlockPos pos, String encodedItems) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteStationFuelPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteStationFuelPayload::write, SetWorkSiteStationFuelPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteStationFuelPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_station_fuel"));

    private SetWorkSiteStationFuelPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readUtf());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeUtf(this.encodedItems);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteStationFuelPayload> type() {
        return TYPE;
    }
}
