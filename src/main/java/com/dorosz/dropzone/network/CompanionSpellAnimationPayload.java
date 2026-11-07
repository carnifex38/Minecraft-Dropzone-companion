package com.dorosz.dropzone.network;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CompanionSpellAnimationPayload(int entityId, String spellId, Phase phase) implements CustomPacketPayload {
    public enum Phase {
        START,
        FINISH,
        CANCEL
    }

    public static final StreamCodec<FriendlyByteBuf, CompanionSpellAnimationPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionSpellAnimationPayload::write, CompanionSpellAnimationPayload::new);
    public static final CustomPacketPayload.Type<CompanionSpellAnimationPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "spell_animation"));

    private CompanionSpellAnimationPayload(FriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readUtf(), buffer.readEnum(Phase.class));
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeUtf(this.spellId);
        buffer.writeEnum(this.phase);
    }

    @Override
    public CustomPacketPayload.Type<CompanionSpellAnimationPayload> type() {
        return TYPE;
    }
}
