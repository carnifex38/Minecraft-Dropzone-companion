package com.dorosz.dropzone.chat;

import java.util.EnumMap;
import java.util.Map;

public record ChatConfigSnapshot(
        boolean masterEnabled,
        boolean bubbleEnabled,
        Map<DialogueCategory, Boolean> categoryEnabled,
        Map<DialogueCategory, Double> categoryFrequency
) {
    public static final DialogueCategory[] GATED_CATEGORIES = {
            DialogueCategory.EVENT_BARK,
            DialogueCategory.MEMORY_CALLBACK,
            DialogueCategory.BANTER,
            DialogueCategory.CHAT_RESPONSE,
            DialogueCategory.COMMAND_ACKNOWLEDGMENT,
            DialogueCategory.NOTICING
    };

    public static final ChatConfigSnapshot DEFAULT = defaultSnapshot();

    private static ChatConfigSnapshot defaultSnapshot() {
        Map<DialogueCategory, Boolean> enabled = new EnumMap<>(DialogueCategory.class);
        Map<DialogueCategory, Double> frequency = new EnumMap<>(DialogueCategory.class);
        for (DialogueCategory category : GATED_CATEGORIES) {
            enabled.put(category, true);
            frequency.put(category, 1.0);
        }
        return new ChatConfigSnapshot(true, true, Map.copyOf(enabled), Map.copyOf(frequency));
    }

    public boolean allows(DialogueCategory category) {
        if (category == DialogueCategory.UNGATED) {
            return true;
        }
        return this.masterEnabled && this.categoryEnabled.getOrDefault(category, true);
    }

    public double frequencyFor(DialogueCategory category) {
        return this.categoryFrequency.getOrDefault(category, 1.0);
    }
}
