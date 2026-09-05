package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetWorkSiteStockRulesPayload(BlockPos pos, String encodedRules) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetWorkSiteStockRulesPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetWorkSiteStockRulesPayload::write, SetWorkSiteStockRulesPayload::new);
    public static final CustomPacketPayload.Type<SetWorkSiteStockRulesPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_work_site_stock_rules"));

    private SetWorkSiteStockRulesPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readUtf());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeUtf(this.encodedRules);
    }

    @Override
    public CustomPacketPayload.Type<SetWorkSiteStockRulesPayload> type() {
        return TYPE;
    }
}
