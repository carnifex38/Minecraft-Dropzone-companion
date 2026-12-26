package com.dorosz.dropzone.interaction;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InteractionStyles {
    public static final InteractionStyle UNTIL_THE_PLAYERS_GAME_SAYS = InteractionStyle.SNEAK_RIGHT_CLICK_OPENS;
    private static final Map<UUID, InteractionStyle> chosen = new ConcurrentHashMap<>();

    private InteractionStyles() {
    }

    public static InteractionStyle of(UUID playerId) {
        return chosen.getOrDefault(playerId, UNTIL_THE_PLAYERS_GAME_SAYS);
    }

    public static void update(UUID playerId, InteractionStyle style) {
        chosen.put(playerId, style);
    }

    public static void clear(UUID playerId) {
        chosen.remove(playerId);
    }

    public static void clearAll() {
        chosen.clear();
    }
}
