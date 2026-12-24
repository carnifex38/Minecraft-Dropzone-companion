package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetSparsOnItsOwnPayload(int entityId, boolean allowed) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetSparsOnItsOwnPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetSparsOnItsOwnPayload::write, SetSparsOnItsOwnPayload::new);
    public static final CustomPacketPayload.Type<SetSparsOnItsOwnPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_spars_on_its_own"));

    private SetSparsOnItsOwnPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.allowed);
    }

    @Override
    public CustomPacketPayload.Type<SetSparsOnItsOwnPayload> type() {
        return TYPE;
    }
}
