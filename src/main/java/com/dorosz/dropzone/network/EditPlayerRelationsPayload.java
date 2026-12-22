package com.dorosz.dropzone.network;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.social.PlayerRelations;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EditPlayerRelationsPayload(Operation operation, boolean flag, String name, UUID playerId) implements CustomPacketPayload {
    public enum Operation {
        SET_PROTECT_FROM_OWNER,
        ADD_ALLY,
        ADD_ENEMY,
        REMOVE
    }

    private static final UUID NO_PLAYER = new UUID(0L, 0L);

    public static final StreamCodec<FriendlyByteBuf, EditPlayerRelationsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(EditPlayerRelationsPayload::write, EditPlayerRelationsPayload::new);
    public static final CustomPacketPayload.Type<EditPlayerRelationsPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "edit_player_relations"));

    private EditPlayerRelationsPayload(FriendlyByteBuf buffer) {
        this(buffer.readEnum(Operation.class), buffer.readBoolean(), buffer.readUtf(PlayerRelations.MAX_NAME_LENGTH), buffer.readUUID());
    }

    public static EditPlayerRelationsPayload setProtectFromOwner(boolean protect) {
        return new EditPlayerRelationsPayload(Operation.SET_PROTECT_FROM_OWNER, protect, "", NO_PLAYER);
    }

    public static EditPlayerRelationsPayload setFriendlyFire(boolean friendlyFire) {
        return setProtectFromOwner(!friendlyFire);
    }

    public static EditPlayerRelationsPayload add(PlayerRelations.Kind kind, String name) {
        return new EditPlayerRelationsPayload(kind == PlayerRelations.Kind.ALLY ? Operation.ADD_ALLY : Operation.ADD_ENEMY, false, name, NO_PLAYER);
    }

    public static EditPlayerRelationsPayload remove(UUID playerId) {
        return new EditPlayerRelationsPayload(Operation.REMOVE, false, "", playerId);
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(this.operation);
        buffer.writeBoolean(this.flag);
        buffer.writeUtf(this.name, PlayerRelations.MAX_NAME_LENGTH);
        buffer.writeUUID(this.playerId);
    }

    @Override
    public CustomPacketPayload.Type<EditPlayerRelationsPayload> type() {
        return TYPE;
    }
}
