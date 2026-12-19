package com.dorosz.dropzone.social.conversation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ConversationBook {
    private static final Map<UUID, ConversationLedger> LEDGERS = new ConcurrentHashMap<>();

    private ConversationBook() {}

    public static ConversationLedger of(UUID owner) {
        return LEDGERS.computeIfAbsent(owner, id -> new ConversationLedger());
    }

    public static void clear(UUID owner) {
        LEDGERS.remove(owner);
    }

    public static void clearAll() {
        LEDGERS.clear();
    }
}
