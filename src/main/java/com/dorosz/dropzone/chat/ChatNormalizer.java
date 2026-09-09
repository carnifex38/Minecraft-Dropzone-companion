package com.dorosz.dropzone.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ChatNormalizer {
    public static final int MAX_LENGTH = 256;

    private ChatNormalizer() {}

    public static List<String> words(String rawText) {
        String truncated = rawText.length() > MAX_LENGTH ? rawText.substring(0, MAX_LENGTH) : rawText;
        String normalized = truncated.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ");
        List<String> words = new ArrayList<>();
        for (String word : normalized.trim().split("\\s+")) {
            if (!word.isEmpty()) {
                words.add(word);
            }
        }
        return words;
    }
}
