package com.dorosz.dropzone.social;

import java.util.List;
import java.util.Locale;

public final class DialogueDetail {
    private static final String CALLBACK_PREFIX = "callback.";
    private static final List<String> COMPANION_NAME_TRIGGER_PREFIXES = List.of("banter.", "event.ally_");

    private DialogueDetail() {}

    public static String forTrigger(String triggerKey, String detail) {
        return namesACompanion(triggerKey) ? detail : detail.toLowerCase(Locale.ROOT);
    }

    static boolean namesACompanion(String triggerKey) {
        String eventKey = triggerKey.startsWith(CALLBACK_PREFIX) ? triggerKey.substring(CALLBACK_PREFIX.length()) : triggerKey;
        return COMPANION_NAME_TRIGGER_PREFIXES.stream().anyMatch(eventKey::startsWith);
    }
}
