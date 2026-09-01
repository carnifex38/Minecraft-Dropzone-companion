package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ReleaseWorkSiteClaimPayload(BlockPos pos) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, ReleaseWorkSiteClaimPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ReleaseWorkSiteClaimPayload::write, ReleaseWorkSiteClaimPayload::new);
    public static final CustomPacketPayload.Type<ReleaseWorkSiteClaimPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "release_work_site_claim"));

    private ReleaseWorkSiteClaimPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public CustomPacketPayload.Type<ReleaseWorkSiteClaimPayload> type() {
        return TYPE;
    }
}
