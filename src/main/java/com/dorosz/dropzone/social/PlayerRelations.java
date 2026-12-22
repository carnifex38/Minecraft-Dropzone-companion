package com.dorosz.dropzone.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class PlayerRelations extends SavedData {
    private static final String DATA_ID = "dropzone_player_relations";
    public static final int MAX_PLAYERS_PER_LIST = 32;
    public static final int MAX_NAME_LENGTH = 16;

    public enum Kind {
        ALLY,
        ENEMY
    }

    public enum AddResult {
        ADDED,
        IS_OWNER,
        LIST_FULL
    }

    public record Entry(UUID id, String name) {}

    public record Snapshot(boolean protectFromOwner, List<Entry> allies, List<Entry> enemies) {
        public static final Snapshot DEFAULT = new Snapshot(true, List.of(), List.of());

        public boolean friendlyFire() {
            return !this.protectFromOwner;
        }
    }

    private static final class OwnerLists {
        private boolean protectFromOwner = true;
        private final Map<UUID, String> allies = new LinkedHashMap<>();
        private final Map<UUID, String> enemies = new LinkedHashMap<>();

        private Map<UUID, String> list(Kind kind) {
            return kind == Kind.ALLY ? this.allies : this.enemies;
        }

        private boolean isDefault() {
            return this.protectFromOwner && this.allies.isEmpty() && this.enemies.isEmpty();
        }
    }

    private final Map<UUID, OwnerLists> byOwner = new HashMap<>();

    public static PlayerRelations get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PlayerRelations::new, PlayerRelations::load), DATA_ID);
    }

    public boolean protectsFromOwner(UUID owner) {
        OwnerLists lists = this.byOwner.get(owner);
        return lists == null || lists.protectFromOwner;
    }

    public boolean has(UUID owner, Kind kind, UUID player) {
        OwnerLists lists = this.byOwner.get(owner);
        return lists != null && lists.list(kind).containsKey(player);
    }

    public boolean isAlly(UUID owner, UUID player) {
        return this.has(owner, Kind.ALLY, player);
    }

    public boolean isEnemy(UUID owner, UUID player) {
        return this.has(owner, Kind.ENEMY, player);
    }

    public boolean hasAny(UUID owner, Kind kind) {
        OwnerLists lists = this.byOwner.get(owner);
        return lists != null && !lists.list(kind).isEmpty();
    }

    public Snapshot snapshot(UUID owner) {
        OwnerLists lists = this.byOwner.get(owner);
        if (lists == null) {
            return Snapshot.DEFAULT;
        }
        return new Snapshot(lists.protectFromOwner, entries(lists.allies), entries(lists.enemies));
    }

    public void setProtectFromOwner(UUID owner, boolean protect) {
        OwnerLists lists = this.byOwner.computeIfAbsent(owner, id -> new OwnerLists());
        if (lists.protectFromOwner != protect) {
            lists.protectFromOwner = protect;
            this.changed(owner, lists);
        }
    }

    public AddResult add(UUID owner, Kind kind, UUID player, String name) {
        if (owner.equals(player)) {
            return AddResult.IS_OWNER;
        }
        OwnerLists lists = this.byOwner.computeIfAbsent(owner, id -> new OwnerLists());
        Map<UUID, String> target = lists.list(kind);
        if (!target.containsKey(player) && target.size() >= MAX_PLAYERS_PER_LIST) {
            this.changed(owner, lists);
            return AddResult.LIST_FULL;
        }
        lists.list(kind == Kind.ALLY ? Kind.ENEMY : Kind.ALLY).remove(player);
        target.put(player, name);
        this.changed(owner, lists);
        return AddResult.ADDED;
    }

    public void remove(UUID owner, UUID player) {
        OwnerLists lists = this.byOwner.get(owner);
        if (lists == null) {
            return;
        }
        boolean removed = lists.allies.remove(player) != null;
        removed |= lists.enemies.remove(player) != null;
        if (removed) {
            this.changed(owner, lists);
        }
    }

    private void changed(UUID owner, OwnerLists lists) {
        if (lists.isDefault()) {
            this.byOwner.remove(owner);
        }
        this.setDirty();
    }

    private static List<Entry> entries(Map<UUID, String> players) {
        List<Entry> entries = new ArrayList<>(players.size());
        players.forEach((id, name) -> entries.add(new Entry(id, name)));
        return List.copyOf(entries);
    }

    public static PlayerRelations load(CompoundTag tag, HolderLookup.Provider registries) {
        PlayerRelations data = new PlayerRelations();
        ListTag owners = tag.getList("Owners", 10);
        for (int i = 0; i < owners.size(); i++) {
            CompoundTag ownerTag = owners.getCompound(i);
            if (!ownerTag.hasUUID("Owner")) {
                continue;
            }
            OwnerLists lists = new OwnerLists();
            lists.protectFromOwner = !ownerTag.contains("Protect") || ownerTag.getBoolean("Protect");
            readPlayers(ownerTag.getList("Allies", 10), lists.allies);
            readPlayers(ownerTag.getList("Enemies", 10), lists.enemies);
            if (!lists.isDefault()) {
                data.byOwner.put(ownerTag.getUUID("Owner"), lists);
            }
        }
        return data;
    }

    private static void readPlayers(ListTag list, Map<UUID, String> into) {
        for (int i = 0; i < list.size() && into.size() < MAX_PLAYERS_PER_LIST; i++) {
            CompoundTag playerTag = list.getCompound(i);
            if (playerTag.hasUUID("Id")) {
                into.put(playerTag.getUUID("Id"), playerTag.getString("Name"));
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag owners = new ListTag();
        for (Map.Entry<UUID, OwnerLists> entry : this.byOwner.entrySet()) {
            CompoundTag ownerTag = new CompoundTag();
            ownerTag.putUUID("Owner", entry.getKey());
            ownerTag.putBoolean("Protect", entry.getValue().protectFromOwner);
            ownerTag.put("Allies", writePlayers(entry.getValue().allies));
            ownerTag.put("Enemies", writePlayers(entry.getValue().enemies));
            owners.add(ownerTag);
        }
        tag.put("Owners", owners);
        return tag;
    }

    private static ListTag writePlayers(Map<UUID, String> players) {
        ListTag list = new ListTag();
        players.forEach((id, name) -> {
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID("Id", id);
            playerTag.putString("Name", name);
            list.add(playerTag);
        });
        return list;
    }
}
