package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionWeaponSwingPayload(int entityId, String animationId, int windUpTicks, float swingTicks, float windUpShare)
        implements CustomPacketPayload {

    public static final StreamCodec<FriendlyByteBuf, CompanionWeaponSwingPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionWeaponSwingPayload::write, CompanionWeaponSwingPayload::new);

    public static final CustomPacketPayload.Type<CompanionWeaponSwingPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "weapon_swing"));

    private CompanionWeaponSwingPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(), buffer.readVarInt(), buffer.readFloat(), buffer.readFloat());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.animationId);
        buffer.writeVarInt(this.windUpTicks);
        buffer.writeFloat(this.swingTicks);
        buffer.writeFloat(this.windUpShare);
    }

    @Override
    public CustomPacketPayload.Type<CompanionWeaponSwingPayload> type() {
        return TYPE;
    }
}
