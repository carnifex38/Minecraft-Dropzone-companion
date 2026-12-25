package com.dorosz.dropzone.homebase;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.growth.GrowthService;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class CompanionRegistry extends SavedData {
    private static final String DATA_ID = "dropzone_companion_registry";
    public static final int WAKE_TICKET_TIMEOUT_TICKS = 20 * 10;
    private static final int WAKE_TICKET_DISTANCE = 1;
    private static final int LEGACY_ENTRY_Y = 64;
    private static final TicketType<ChunkPos> WAKE_TICKET = TicketType.create(
            "dropzone_recall_wake", Comparator.comparingLong(ChunkPos::toLong), WAKE_TICKET_TIMEOUT_TICKS);

    public record Entry(UUID ownerUUID, String name, String skinId, String skinUrl, ResourceKey<Level> dimension, BlockPos blockPos, CompanionMode mode,
                        long summonReadyAt, boolean awayRecovering, boolean readyNoticeOwed, int picksWaiting) {
        public ChunkPos chunkPos() {
            return new ChunkPos(this.blockPos);
        }

        private Entry withReadyNoticeOwed(boolean owed) {
            return new Entry(this.ownerUUID, this.name, this.skinId, this.skinUrl, this.dimension, this.blockPos, this.mode,
                    this.summonReadyAt, this.awayRecovering, owed, this.picksWaiting);
        }
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static CompanionRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CompanionRegistry::new, CompanionRegistry::load), DATA_ID);
    }

    public static void refresh(CompanionEntity companion) {
        if (!companion.isTame() || !(companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        UUID ownerUUID = companion.getOwnerUUID();
        if (ownerUUID == null) {
            return;
        }
        get(serverLevel.getServer()).put(companion.getUUID(), ownerUUID, companion.getName().getString(),
                companion.getSkinId(), companion.getSkinUrl(), serverLevel.dimension(), companion.blockPosition(), companion.getMode(),
                companion.summonReadyAt(), companion.isAwayRecovering(), GrowthService.picksWaiting(companion, ownerUUID));
    }

    public static void oweReadyNotice(MinecraftServer server, UUID companionUUID) {
        get(server).setReadyNoticeOwed(companionUUID, true);
    }

    public static void readyNoticeGiven(MinecraftServer server, UUID companionUUID) {
        get(server).setReadyNoticeOwed(companionUUID, false);
    }

    public static Map<UUID, Entry> owedAReadyNotice(MinecraftServer server) {
        Map<UUID, Entry> result = new HashMap<>();
        for (Map.Entry<UUID, Entry> entry : get(server).entries.entrySet()) {
            if (entry.getValue().readyNoticeOwed()) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    @Nullable
    public static Entry entryOf(MinecraftServer server, UUID companionUUID) {
        return get(server).entries.get(companionUUID);
    }

    public static void forget(MinecraftServer server, UUID companionUUID) {
        get(server).remove(companionUUID);
    }

    public static Map<UUID, Entry> ownedBy(MinecraftServer server, UUID ownerUUID) {
        Map<UUID, Entry> result = new HashMap<>();
        for (Map.Entry<UUID, Entry> entry : get(server).entries.entrySet()) {
            if (entry.getValue().ownerUUID().equals(ownerUUID)) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    public static void wake(MinecraftServer server, UUID companionUUID) {
        Entry entry = get(server).entries.get(companionUUID);
        if (entry == null) {
            return;
        }
        ServerLevel level = server.getLevel(entry.dimension());
        if (level != null) {
            wake(level, entry.chunkPos());
        }
    }

    public static void wake(ServerLevel level, ChunkPos chunkPos) {
        level.getChunkSource().addRegionTicket(WAKE_TICKET, chunkPos, WAKE_TICKET_DISTANCE, chunkPos);
    }

    @Nullable
    public static CompanionEntity tryGetLoaded(MinecraftServer server, UUID companionUUID) {
        Entry entry = get(server).entries.get(companionUUID);
        if (entry == null) {
            return null;
        }
        ServerLevel level = server.getLevel(entry.dimension());
        if (level == null) {
            return null;
        }
        return level.getEntity(companionUUID) instanceof CompanionEntity companion ? companion : null;
    }

    private void put(UUID companionUUID, UUID ownerUUID, String name, String skinId, String skinUrl, ResourceKey<Level> dimension,
                     BlockPos blockPos, CompanionMode mode, long summonReadyAt, boolean awayRecovering, int picksWaiting) {
        Entry previous = this.entries.get(companionUUID);
        boolean readyNoticeOwed = previous != null && previous.readyNoticeOwed() && awayRecovering;
        this.entries.put(companionUUID, new Entry(ownerUUID, name, skinId, skinUrl, dimension, blockPos.immutable(), mode,
                summonReadyAt, awayRecovering, readyNoticeOwed, picksWaiting));
        this.setDirty();
    }

    private void setReadyNoticeOwed(UUID companionUUID, boolean owed) {
        Entry entry = this.entries.get(companionUUID);
        if (entry != null && entry.readyNoticeOwed() != owed) {
            this.entries.put(companionUUID, entry.withReadyNoticeOwed(owed));
            this.setDirty();
        }
    }

    private void remove(UUID companionUUID) {
        if (this.entries.remove(companionUUID) != null) {
            this.setDirty();
        }
    }

    private static CompanionRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        CompanionRegistry data = new CompanionRegistry();
        ListTag list = tag.getList("Entries", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entryTag = list.getCompound(i);
            try {
                UUID companionUUID = entryTag.getUUID("CompanionUUID");
                UUID ownerUUID = entryTag.getUUID("OwnerUUID");
                String name = entryTag.getString("Name");
                String skinId = entryTag.getString("SkinId");
                String skinUrl = entryTag.getString("SkinUrl");
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(entryTag.getString("Dimension")));
                data.entries.put(companionUUID, new Entry(ownerUUID, name, skinId, skinUrl, dimension, blockPosFrom(entryTag), modeFrom(entryTag),
                        entryTag.getLong("SummonReadyAt"), entryTag.getBoolean("AwayRecovering"), entryTag.getBoolean("ReadyNoticeOwed"),
                        entryTag.getInt("PicksWaiting")));
            } catch (RuntimeException ignored) {

            }
        }
        return data;
    }

    private static BlockPos blockPosFrom(CompoundTag entryTag) {
        if (entryTag.contains("X", Tag.TAG_INT)) {
            return new BlockPos(entryTag.getInt("X"), entryTag.getInt("Y"), entryTag.getInt("Z"));
        }
        ChunkPos chunkPos = new ChunkPos(entryTag.getInt("ChunkX"), entryTag.getInt("ChunkZ"));
        return new BlockPos(chunkPos.getMiddleBlockX(), LEGACY_ENTRY_Y, chunkPos.getMiddleBlockZ());
    }

    private static CompanionMode modeFrom(CompoundTag entryTag) {
        if (!entryTag.contains("Mode", Tag.TAG_STRING)) {
            return CompanionMode.WANDER;
        }
        try {
            return CompanionMode.valueOf(entryTag.getString("Mode"));
        } catch (IllegalArgumentException unknownMode) {
            return CompanionMode.WANDER;
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Entry> entry : this.entries.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID("CompanionUUID", entry.getKey());
            entryTag.putUUID("OwnerUUID", entry.getValue().ownerUUID());
            entryTag.putString("Name", entry.getValue().name());
            entryTag.putString("SkinId", entry.getValue().skinId());
            entryTag.putString("SkinUrl", entry.getValue().skinUrl());
            entryTag.putString("Dimension", entry.getValue().dimension().location().toString());
            entryTag.putInt("X", entry.getValue().blockPos().getX());
            entryTag.putInt("Y", entry.getValue().blockPos().getY());
            entryTag.putInt("Z", entry.getValue().blockPos().getZ());
            entryTag.putString("Mode", entry.getValue().mode().name());
            entryTag.putLong("SummonReadyAt", entry.getValue().summonReadyAt());
            entryTag.putBoolean("AwayRecovering", entry.getValue().awayRecovering());
            entryTag.putBoolean("ReadyNoticeOwed", entry.getValue().readyNoticeOwed());
            entryTag.putInt("PicksWaiting", entry.getValue().picksWaiting());
            list.add(entryTag);
        }
        tag.put("Entries", list);
        return tag;
    }
}
