package com.dorosz.dropzone.chat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.util.RandomSource;

public final class ChatConfigRegistry {
    private static final Map<UUID, ChatConfigSnapshot> settings = new ConcurrentHashMap<>();

    private ChatConfigRegistry() {}

    public static boolean allows(UUID playerId, DialogueCategory category, RandomSource random) {
        ChatConfigSnapshot snapshot = settings.getOrDefault(playerId, ChatConfigSnapshot.DEFAULT);
        if (!snapshot.allows(category)) {
            return false;
        }
        double frequency = snapshot.frequencyFor(category);
        return frequency >= 1.0 || random.nextDouble() < frequency;
    }

    public static boolean allowsBubble(UUID playerId) {
        return settings.getOrDefault(playerId, ChatConfigSnapshot.DEFAULT).bubbleEnabled();
    }

    public static void update(UUID playerId, ChatConfigSnapshot snapshot) {
        settings.put(playerId, snapshot);
    }

    public static void clear(UUID playerId) {
        settings.remove(playerId);
    }

    public static void clearAll() {
        settings.clear();
    }
}
