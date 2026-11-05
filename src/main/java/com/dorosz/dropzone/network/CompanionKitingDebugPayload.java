package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record CompanionKitingDebugPayload(
        int entityId, List<Vec3> chasers, Vec3 heading, float gapBisectorDegrees, float gapWidthDegrees, int pace,
        float strikeRange, float backOffRange
) implements CustomPacketPayload {
    public static final int MAX_CHASERS = 16;

    public CompanionKitingDebugPayload {
        if (chasers.size() > MAX_CHASERS) {
            throw new IllegalArgumentException("Dropzone kiting debug payloads cannot exceed " + MAX_CHASERS + " chasers");
        }
        chasers = List.copyOf(chasers);
    }

    public static final StreamCodec<FriendlyByteBuf, CompanionKitingDebugPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionKitingDebugPayload::write, CompanionKitingDebugPayload::new);

    public static final CustomPacketPayload.Type<CompanionKitingDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_kiting"));

    private CompanionKitingDebugPayload(FriendlyByteBuf buffer) {
        this(
                buffer.readInt(),
                readChasers(buffer),
                buffer.readVec3(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readByte(),
                buffer.readFloat(),
                buffer.readFloat()
        );
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeVarInt(this.chasers.size());
        for (Vec3 chaser : this.chasers) {
            buffer.writeVec3(chaser);
        }
        buffer.writeVec3(this.heading);
        buffer.writeFloat(this.gapBisectorDegrees);
        buffer.writeFloat(this.gapWidthDegrees);
        buffer.writeByte(this.pace);
        buffer.writeFloat(this.strikeRange);
        buffer.writeFloat(this.backOffRange);
    }

    private static List<Vec3> readChasers(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_CHASERS) {
            throw new DecoderException("Invalid Dropzone kiting debug chaser count: " + count);
        }
        List<Vec3> chasers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            chasers.add(buffer.readVec3());
        }
        return chasers;
    }

    @Override
    public CustomPacketPayload.Type<CompanionKitingDebugPayload> type() {
        return TYPE;
    }
}
