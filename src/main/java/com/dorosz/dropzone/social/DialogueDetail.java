package com.dorosz.dropzone.social;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class DialogueDetail {
    private static final String CALLBACK_PREFIX = "callback.";
    private static final List<String> COMPANION_NAME_TRIGGER_PREFIXES = List.of("banter.", "event.ally_");
    private static final Pattern ARTICLE_BEFORE_SLOT = Pattern.compile("\\b([Aa])n?(\\s+%s)");
    private static final String VOWELS = "aeiou";

    private DialogueDetail() {}

    public static String format(String line, String triggerKey, String detail) {
        String spoken = forTrigger(triggerKey, detail);
        return agreeArticles(line, spoken).formatted(spoken);
    }

    public static String forTrigger(String triggerKey, String detail) {
        return namesACompanion(triggerKey) ? detail : detail.toLowerCase(Locale.ROOT);
    }

    static String agreeArticles(String line, String detail) {
        if (detail.isEmpty()) {
            return line;
        }
        String ending = startsWithVowel(detail) ? "n" : "";
        return ARTICLE_BEFORE_SLOT.matcher(line).replaceAll(match -> match.group(1) + ending + match.group(2));
    }

    static boolean namesACompanion(String triggerKey) {
        String eventKey = triggerKey.startsWith(CALLBACK_PREFIX) ? triggerKey.substring(CALLBACK_PREFIX.length()) : triggerKey;
        return COMPANION_NAME_TRIGGER_PREFIXES.stream().anyMatch(eventKey::startsWith);
    }

    private static boolean startsWithVowel(String text) {
        return VOWELS.indexOf(Character.toLowerCase(text.charAt(0))) >= 0;
    }
}
