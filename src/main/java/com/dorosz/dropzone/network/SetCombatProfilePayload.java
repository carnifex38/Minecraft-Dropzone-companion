package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetCombatProfilePayload(int entityId, CombatProfile profile) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetCombatProfilePayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetCombatProfilePayload::write, SetCombatProfilePayload::new);
    public static final CustomPacketPayload.Type<SetCombatProfilePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_combat_profile"));

    private SetCombatProfilePayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readEnum(CombatProfile.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeEnum(this.profile);
    }

    @Override
    public CustomPacketPayload.Type<SetCombatProfilePayload> type() {
        return TYPE;
    }
}
