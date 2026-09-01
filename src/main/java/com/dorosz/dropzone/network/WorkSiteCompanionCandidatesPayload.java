package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WorkSiteCompanionCandidatesPayload(BlockPos pos, List<Option> options) implements CustomPacketPayload {
    public record Option(UUID companionId, String name) {}

    public static final StreamCodec<FriendlyByteBuf, WorkSiteCompanionCandidatesPayload> STREAM_CODEC =
            CustomPacketPayload.codec(WorkSiteCompanionCandidatesPayload::write, WorkSiteCompanionCandidatesPayload::new);
    public static final CustomPacketPayload.Type<WorkSiteCompanionCandidatesPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "work_site_companion_candidates"));

    private WorkSiteCompanionCandidatesPayload(FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), readOptions(buffer));
    }

    private static List<Option> readOptions(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<Option> options = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            options.add(new Option(buffer.readUUID(), buffer.readUtf()));
        }
        return options;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeVarInt(this.options.size());
        for (Option option : this.options) {
            buffer.writeUUID(option.companionId());
            buffer.writeUtf(option.name());
        }
    }

    @Override
    public CustomPacketPayload.Type<WorkSiteCompanionCandidatesPayload> type() {
        return TYPE;
    }
}
