package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestWorkSiteCompanionCandidatesPayload(BlockPos pos) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, RequestWorkSiteCompanionCandidatesPayload> STREAM_CODEC =
            CustomPacketPayload.codec(RequestWorkSiteCompanionCandidatesPayload::write, RequestWorkSiteCompanionCandidatesPayload::new);
    public static final CustomPacketPayload.Type<RequestWorkSiteCompanionCandidatesPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "request_work_site_companion_candidates"));

    private RequestWorkSiteCompanionCandidatesPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public CustomPacketPayload.Type<RequestWorkSiteCompanionCandidatesPayload> type() {
        return TYPE;
    }
}
