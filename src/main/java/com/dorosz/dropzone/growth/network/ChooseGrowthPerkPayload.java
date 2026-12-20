package com.dorosz.dropzone.growth.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.growth.state.GrowthPicks;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ChooseGrowthPerkPayload(int entityId, String trackId, int tierIndex, int slotIndex, int optionIndex) implements CustomPacketPayload {
    public static final int MAX_TRACK_ID_LENGTH = 64;

    public static final StreamCodec<FriendlyByteBuf, ChooseGrowthPerkPayload> STREAM_CODEC =
            CustomPacketPayload.codec(ChooseGrowthPerkPayload::write, ChooseGrowthPerkPayload::new);
    public static final CustomPacketPayload.Type<ChooseGrowthPerkPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "choose_growth_perk"));

    private ChooseGrowthPerkPayload(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readUtf(MAX_TRACK_ID_LENGTH), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    }

    public GrowthPicks.Request request() {
        return new GrowthPicks.Request(this.trackId, this.tierIndex, this.slotIndex, this.optionIndex);
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entityId);
        buffer.writeUtf(this.trackId, MAX_TRACK_ID_LENGTH);
        buffer.writeVarInt(this.tierIndex);
        buffer.writeVarInt(this.slotIndex);
        buffer.writeVarInt(this.optionIndex);
    }

    @Override
    public CustomPacketPayload.Type<ChooseGrowthPerkPayload> type() {
        return TYPE;
    }
}
