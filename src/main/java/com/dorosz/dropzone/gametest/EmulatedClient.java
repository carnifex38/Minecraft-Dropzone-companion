package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;

import javax.annotation.Nullable;

import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

final class EmulatedClient {
    private static final float CHUNKS_PER_TICK_THE_CLIENT_ASKS_FOR = 64.0F;

    private final ServerPlayer player;
    private final Queue<Object> outbound;
    private final LongSet loadedChunks = new LongOpenHashSet();
    private final Map<Integer, SeenEntity> entities = new HashMap<>();
    private final Map<UUID, Vec3> lastSpawnPositions = new HashMap<>();
    private final Map<UUID, Integer> spawnCounts = new HashMap<>();
    private final List<String> chatKeys = new ArrayList<>();

    private EmulatedClient(ServerPlayer player) {
        this.player = player;
        this.outbound = ((EmbeddedChannel) player.connection.getConnection().channel()).outboundMessages();
    }

    static EmulatedClient watching(ServerPlayer player) {
        return new EmulatedClient(player);
    }

    void tick() {
        this.player.serverLevel().getChunkSource().move(this.player);
        Object message;
        while ((message = this.outbound.poll()) != null) {
            if (message instanceof Packet<?> packet) {
                this.handle(packet);
            }
        }
        for (SeenEntity seen : this.entities.values()) {
            seen.applyPendingMoveIfTicking(this.loadedChunks);
        }
    }

    boolean shows(UUID entityId) {
        return this.seen(entityId) != null;
    }

    Optional<Vec3> drawnPosition(UUID entityId) {
        SeenEntity seen = this.seen(entityId);
        return seen == null ? Optional.empty() : Optional.of(seen.position);
    }

    boolean ticksEntity(UUID entityId) {
        SeenEntity seen = this.seen(entityId);
        return seen != null && seen.ticks(this.loadedChunks);
    }

    Optional<Vec3> lastSpawnPosition(UUID entityId) {
        return Optional.ofNullable(this.lastSpawnPositions.get(entityId));
    }

    int spawnCount(UUID entityId) {
        return this.spawnCounts.getOrDefault(entityId, 0);
    }

    long chatCount(String translationKey) {
        return this.chatKeys.stream().filter(translationKey::equals).count();
    }

    String describe(UUID entityId) {
        return "spawn messages: " + this.spawnCount(entityId)
                + ", last spawn at " + this.lastSpawnPosition(entityId).map(Vec3::toString).orElse("never")
                + ", drawn at " + this.drawnPosition(entityId).map(Vec3::toString).orElse("nowhere")
                + ", ticking there: " + this.ticksEntity(entityId);
    }

    private void handle(Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(this::handle);
        } else if (packet instanceof ClientboundChunkBatchFinishedPacket) {
            this.player.connection.chunkSender.onChunkBatchReceivedByClient(CHUNKS_PER_TICK_THE_CLIENT_ASKS_FOR);
        } else if (packet instanceof ClientboundLevelChunkWithLightPacket chunk) {
            this.loadedChunks.add(ChunkPos.asLong(chunk.getX(), chunk.getZ()));
        } else if (packet instanceof ClientboundForgetLevelChunkPacket forget) {
            this.loadedChunks.remove(forget.pos().toLong());
        } else if (packet instanceof ClientboundAddEntityPacket add) {
            Vec3 position = new Vec3(add.getX(), add.getY(), add.getZ());
            this.entities.put(add.getId(), new SeenEntity(add.getUUID(), position));
            this.lastSpawnPositions.put(add.getUUID(), position);
            this.spawnCounts.merge(add.getUUID(), 1, Integer::sum);
        } else if (packet instanceof ClientboundRemoveEntitiesPacket remove) {
            remove.getEntityIds().forEach((int id) -> this.entities.remove(id));
        } else if (packet instanceof ClientboundTeleportEntityPacket teleport) {
            SeenEntity seen = this.entities.get(teleport.getId());
            if (seen != null) {
                seen.teleportTarget(new Vec3(teleport.getX(), teleport.getY(), teleport.getZ()));
            }
        } else if (packet instanceof ClientboundMoveEntityPacket move && move.hasPosition()) {
            Entity moved = move.getEntity(this.player.serverLevel());
            SeenEntity seen = moved == null ? null : this.entities.get(moved.getId());
            if (seen != null) {
                seen.relativeTarget(move.getXa(), move.getYa(), move.getZa());
            }
        } else if (packet instanceof ClientboundSystemChatPacket chat
                && chat.content().getContents() instanceof TranslatableContents contents) {
            this.chatKeys.add(contents.getKey());
        }
    }

    @Nullable
    private SeenEntity seen(UUID entityId) {
        for (SeenEntity seen : this.entities.values()) {
            if (seen.uuid.equals(entityId)) {
                return seen;
            }
        }
        return null;
    }

    private static final class SeenEntity {
        private final UUID uuid;
        private final VecDeltaCodec codec = new VecDeltaCodec();
        private Vec3 position;
        @Nullable
        private Vec3 pendingTarget;

        private SeenEntity(UUID uuid, Vec3 position) {
            this.uuid = uuid;
            this.position = position;
            this.codec.setBase(position);
        }

        private void teleportTarget(Vec3 target) {
            this.codec.setBase(target);
            this.pendingTarget = target;
        }

        private void relativeTarget(long xa, long ya, long za) {
            Vec3 target = this.codec.decode(xa, ya, za);
            this.codec.setBase(target);
            this.pendingTarget = target;
        }

        private boolean ticks(LongSet loadedChunks) {
            return loadedChunks.contains(new ChunkPos(BlockPos.containing(this.position)).toLong());
        }

        private void applyPendingMoveIfTicking(LongSet loadedChunks) {
            if (this.pendingTarget != null && this.ticks(loadedChunks)) {
                this.position = this.pendingTarget;
                this.pendingTarget = null;
            }
        }
    }
}
