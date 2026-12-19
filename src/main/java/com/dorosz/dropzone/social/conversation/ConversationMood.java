package com.dorosz.dropzone.social.conversation;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.DoubleSupplier;

public enum ConversationMood {
    AGREE,
    WORRY,
    TEASE,
    SHRUG;

    public static final List<ConversationMood> FRIENDLY_PREFERENCE = List.of(WORRY, AGREE, SHRUG, TEASE);
    public static final List<ConversationMood> NEUTRAL_PREFERENCE = List.of(AGREE, SHRUG, WORRY, TEASE);
    public static final List<ConversationMood> RIVAL_PREFERENCE = List.of(TEASE, SHRUG, AGREE, WORRY);

    public String poolKey() {
        return "banter.topic.reply." + this.name().toLowerCase(Locale.ROOT);
    }

    public static ConversationMood choose(Set<ConversationMood> allowed, List<ConversationMood> preference, DoubleSupplier random) {
        double total = 0.0;
        for (int rank = 0; rank < preference.size(); rank++) {
            if (allowed.contains(preference.get(rank))) {
                total += weightOf(rank, preference.size());
            }
        }
        if (total <= 0.0) {
            return AGREE;
        }
        double roll = random.getAsDouble() * total;
        ConversationMood last = AGREE;
        for (int rank = 0; rank < preference.size(); rank++) {
            ConversationMood mood = preference.get(rank);
            if (!allowed.contains(mood)) {
                continue;
            }
            last = mood;
            roll -= weightOf(rank, preference.size());
            if (roll < 0.0) {
                return mood;
            }
        }
        return last;
    }

    private static double weightOf(int rank, int size) {
        return size - rank;
    }
}
