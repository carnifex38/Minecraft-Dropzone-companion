package com.dorosz.dropzone.social.conversation;

import java.util.EnumMap;
import java.util.Map;

public final class ConversationLedger {
    public static final long EXCHANGE_GAP_TICKS = 1800L;
    public static final long SAME_SUBJECT_RESET_TICKS = 24000L;

    private long lastExchangeTick = Long.MIN_VALUE;
    private final Map<ConversationTopic, Long> lastSpokenTick = new EnumMap<>(ConversationTopic.class);
    private final Map<ConversationTopic, String> lastSubject = new EnumMap<>(ConversationTopic.class);

    public boolean isOpen(long now) {
        return this.lastExchangeTick == Long.MIN_VALUE
                || now < this.lastExchangeTick
                || now - this.lastExchangeTick >= EXCHANGE_GAP_TICKS;
    }

    public boolean isCoolingDown(ConversationTopic topic, long now) {
        Long last = this.lastSpokenTick.get(topic);
        return last != null && now >= last && now - last < topic.cooldownTicks();
    }

    public boolean repeatsRecentSubject(ConversationTopic topic, String subject, long now) {
        if (!topic.requiresNewSubject()) {
            return false;
        }
        Long last = this.lastSpokenTick.get(topic);
        return last != null
                && subject.equals(this.lastSubject.get(topic))
                && now >= last
                && now - last < SAME_SUBJECT_RESET_TICKS;
    }

    public void recordTopic(ConversationTopic topic, String subject, long now) {
        this.lastSpokenTick.put(topic, now);
        this.lastSubject.put(topic, subject);
        this.lastExchangeTick = now;
    }

    public void recordExchange(long now) {
        this.lastExchangeTick = now;
    }
}
