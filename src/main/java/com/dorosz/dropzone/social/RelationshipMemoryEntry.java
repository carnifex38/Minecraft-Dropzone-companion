package com.dorosz.dropzone.social;

import net.minecraft.nbt.CompoundTag;

public record RelationshipMemoryEntry(String triggerKey, long gameTime, String detail) {
    private static final int MAX_TRIGGER_KEY_LENGTH = 64;
    private static final int MAX_DETAIL_LENGTH = 64;

    public RelationshipMemoryEntry {
        if (triggerKey.length() > MAX_TRIGGER_KEY_LENGTH) {
            triggerKey = triggerKey.substring(0, MAX_TRIGGER_KEY_LENGTH);
        }
        if (detail.length() > MAX_DETAIL_LENGTH) {
            detail = detail.substring(0, MAX_DETAIL_LENGTH);
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("TriggerKey", this.triggerKey);
        tag.putLong("GameTime", this.gameTime);
        tag.putString("Detail", this.detail);
        return tag;
    }

    static RelationshipMemoryEntry load(CompoundTag tag) {
        return new RelationshipMemoryEntry(tag.getString("TriggerKey"), tag.getLong("GameTime"), tag.getString("Detail"));
    }
}
