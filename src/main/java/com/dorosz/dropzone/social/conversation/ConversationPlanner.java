package com.dorosz.dropzone.social.conversation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleSupplier;

public final class ConversationPlanner {
    private ConversationPlanner() {}

    public static Optional<ConversationChoice> plan(
            ConversationSituation situation, ConversationLedger ledger, long now, DoubleSupplier random
    ) {
        if (!ledger.isOpen(now)) {
            return Optional.empty();
        }
        List<ConversationChoice> candidates = new ArrayList<>();
        double total = 0.0;
        for (ConversationTopic topic : ConversationTopic.values()) {
            if (!topic.isEligible(situation) || ledger.isCoolingDown(topic, now)) {
                continue;
            }
            String subject = topic.subjectKey(situation);
            if (ledger.repeatsRecentSubject(topic, subject, now)) {
                continue;
            }
            candidates.add(new ConversationChoice(topic, subject));
            total += topic.weight();
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        double roll = random.getAsDouble() * total;
        for (ConversationChoice candidate : candidates) {
            roll -= candidate.topic().weight();
            if (roll < 0.0) {
                return Optional.of(candidate);
            }
        }
        return Optional.of(candidates.get(candidates.size() - 1));
    }
}
