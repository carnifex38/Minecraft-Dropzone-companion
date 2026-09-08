package com.dorosz.dropzone.social;

import net.minecraft.nbt.CompoundTag;

public record RelationshipMemoryEntry(String triggerKey, long gameTime) {
    private static final int MAX_TRIGGER_KEY_LENGTH = 64;

    public RelationshipMemoryEntry {
        if (triggerKey.length() > MAX_TRIGGER_KEY_LENGTH) {
            triggerKey = triggerKey.substring(0, MAX_TRIGGER_KEY_LENGTH);
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("TriggerKey", this.triggerKey);
        tag.putLong("GameTime", this.gameTime);
        return tag;
    }

    static RelationshipMemoryEntry load(CompoundTag tag) {
        return new RelationshipMemoryEntry(tag.getString("TriggerKey"), tag.getLong("GameTime"));
    }
}
