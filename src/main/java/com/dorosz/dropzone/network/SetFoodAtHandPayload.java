package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.FoodAtHand;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetFoodAtHandPayload(int entityId, FoodAtHand value) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetFoodAtHandPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetFoodAtHandPayload::write, SetFoodAtHandPayload::new);
    public static final CustomPacketPayload.Type<SetFoodAtHandPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_food_at_hand"));

    private SetFoodAtHandPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(FoodAtHand.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.value);
    }

    @Override
    public CustomPacketPayload.Type<SetFoodAtHandPayload> type() {
        return TYPE;
    }
}
