package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent client -&gt; server when the player toggles "Use Lantern" in the Behavior tab
 * (CompanionScreen). The actual dark/awake decision and equipment swap both live server-side
 * (CompanionLanternGoal/CompanionEntity.setLanternWanted()) - this just flips the stored
 * preference. Mirrors ReleaseCompanionPayload's exact record/StreamCodec/Type shape.
 */
public record SetLanternEnabledPayload(int entityId, boolean enabled) implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, SetLanternEnabledPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SetLanternEnabledPayload::write, SetLanternEnabledPayload::new);
    public static final CustomPacketPayload.Type<SetLanternEnabledPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "set_lantern_enabled"));

    private SetLanternEnabledPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBoolean(this.enabled);
    }

    @Override
    public CustomPacketPayload.Type<SetLanternEnabledPayload> type() {
        return TYPE;
    }
}
