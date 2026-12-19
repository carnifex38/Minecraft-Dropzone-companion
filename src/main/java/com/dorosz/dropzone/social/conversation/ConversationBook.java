package com.dorosz.dropzone.social.conversation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ConversationBook {
    private static final Map<UUID, ConversationLedger> LEDGERS = new ConcurrentHashMap<>();
    private static final Map<UUID, AdventureLog> ADVENTURES = new ConcurrentHashMap<>();

    private ConversationBook() {}

    public static ConversationLedger of(UUID owner) {
        return LEDGERS.computeIfAbsent(owner, id -> new ConversationLedger());
    }

    public static AdventureLog adventuresOf(UUID owner) {
        return ADVENTURES.computeIfAbsent(owner, id -> new AdventureLog());
    }

    public static void clear(UUID owner) {
        LEDGERS.remove(owner);
        ADVENTURES.remove(owner);
    }

    public static void clearAll() {
        LEDGERS.clear();
        ADVENTURES.clear();
    }
}
