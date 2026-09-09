package com.dorosz.dropzone.social;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public record RelationshipData(int points, List<RelationshipMemoryEntry> memoryLog) {
    public static final int MAX_MEMORY_ENTRIES = 16;
    public static final RelationshipData EMPTY = new RelationshipData(0, List.of());

    public RelationshipData {
        memoryLog = List.copyOf(memoryLog);
        if (memoryLog.size() > MAX_MEMORY_ENTRIES) {
            memoryLog = memoryLog.subList(memoryLog.size() - MAX_MEMORY_ENTRIES, memoryLog.size());
        }
    }

    public RelationshipTier tier() {
        return RelationshipTier.fromPoints(this.points);
    }

    public RelationshipData withPoints(int newPoints) {
        return new RelationshipData(newPoints, this.memoryLog);
    }

    public RelationshipData withMemoryEntryAdded(RelationshipMemoryEntry entry) {
        List<RelationshipMemoryEntry> updated = new ArrayList<>(this.memoryLog);
        updated.add(entry);
        return new RelationshipData(this.points, updated);
    }

    public RelationshipData withMemoryEntryRemoved(RelationshipMemoryEntry entry) {
        List<RelationshipMemoryEntry> updated = new ArrayList<>(this.memoryLog);
        updated.remove(entry);
        return new RelationshipData(this.points, updated);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Points", this.points);
        ListTag memoryTag = new ListTag();
        for (RelationshipMemoryEntry entry : this.memoryLog) {
            memoryTag.add(entry.save());
        }
        tag.put("MemoryLog", memoryTag);
        return tag;
    }

    public static RelationshipData load(CompoundTag tag) {
        int points = tag.getInt("Points");
        ListTag memoryTag = tag.getList("MemoryLog", 10);
        List<RelationshipMemoryEntry> memoryLog = new ArrayList<>(memoryTag.size());
        for (int i = 0; i < memoryTag.size(); i++) {
            memoryLog.add(RelationshipMemoryEntry.load(memoryTag.getCompound(i)));
        }
        return new RelationshipData(points, memoryLog);
    }
}
