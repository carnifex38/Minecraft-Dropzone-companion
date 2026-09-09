package com.dorosz.dropzone.chat;

import java.util.List;
import java.util.Optional;

public enum ChatIntent {
    GREETING("greeting", List.of("hello", "hi", "hey", "howdy", "greetings", "yo")),
    FEELINGS("chat.feelings", List.of("feel", "feeling", "feelings"));

    private final String triggerKey;
    private final List<String> keywords;

    ChatIntent(String triggerKey, List<String> keywords) {
        this.triggerKey = triggerKey;
        this.keywords = keywords;
    }

    public String triggerKey() {
        return this.triggerKey;
    }

    public static Optional<ChatIntent> match(List<String> words) {
        for (ChatIntent intent : values()) {
            for (String word : words) {
                for (String keyword : intent.keywords) {
                    if (FuzzyMatch.matches(word, keyword)) {
                        return Optional.of(intent);
                    }
                }
            }
        }
        return Optional.empty();
    }
}
