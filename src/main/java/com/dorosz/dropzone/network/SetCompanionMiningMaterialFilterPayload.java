package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCompanionMiningMaterialFilterPayload(int entityId, boolean anyBuildingBlock, int buildingMaterialsMask)
        implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCompanionMiningMaterialFilterPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCompanionMiningMaterialFilterPayload::write, SetCompanionMiningMaterialFilterPayload::new);
    public static final CustomPacketPayload.Type<SetCompanionMiningMaterialFilterPayload> TYPE = new CustomPacketPayload.Type<>(
            ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_companion_mining_material_filter")
    );

    private SetCompanionMiningMaterialFilterPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean(), buffer.readVarInt());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.anyBuildingBlock);
        buffer.writeVarInt(this.buildingMaterialsMask);
    }

    @Override
    public CustomPacketPayload.Type<SetCompanionMiningMaterialFilterPayload> type() {
        return TYPE;
    }
}
