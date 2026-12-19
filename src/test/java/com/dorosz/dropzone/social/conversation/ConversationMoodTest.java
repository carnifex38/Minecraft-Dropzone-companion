package com.dorosz.dropzone.social.conversation;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationMoodTest {
    @Test
    void everyMoodHasItsOwnPoolKey() {
        assertEquals("banter.topic.reply.agree", ConversationMood.AGREE.poolKey());
        assertEquals("banter.topic.reply.worry", ConversationMood.WORRY.poolKey());
        assertEquals("banter.topic.reply.tease", ConversationMood.TEASE.poolKey());
        assertEquals("banter.topic.reply.shrug", ConversationMood.SHRUG.poolKey());
    }

    @Test
    void theLowestRollTakesTheMostPreferredAllowedMood() {
        Set<ConversationMood> allowed = EnumSet.of(ConversationMood.AGREE, ConversationMood.WORRY, ConversationMood.TEASE);

        assertEquals(ConversationMood.WORRY, ConversationMood.choose(allowed, ConversationMood.FRIENDLY_PREFERENCE, () -> 0.0));
        assertEquals(ConversationMood.AGREE, ConversationMood.choose(allowed, ConversationMood.NEUTRAL_PREFERENCE, () -> 0.0));
        assertEquals(ConversationMood.TEASE, ConversationMood.choose(allowed, ConversationMood.RIVAL_PREFERENCE, () -> 0.0));
    }

    @Test
    void theHighestRollTakesTheLeastPreferredAllowedMood() {
        Set<ConversationMood> allowed = EnumSet.of(ConversationMood.AGREE, ConversationMood.WORRY, ConversationMood.TEASE);

        assertEquals(ConversationMood.TEASE, ConversationMood.choose(allowed, ConversationMood.FRIENDLY_PREFERENCE, () -> 0.999999));
    }

    @Test
    void aMoodTheTopicDoesNotAllowIsNeverChosen() {
        Set<ConversationMood> allowed = EnumSet.of(ConversationMood.AGREE, ConversationMood.SHRUG);
        for (int step = 0; step < 1000; step++) {
            double roll = step / 1000.0;
            for (var preference : java.util.List.of(
                    ConversationMood.FRIENDLY_PREFERENCE, ConversationMood.NEUTRAL_PREFERENCE, ConversationMood.RIVAL_PREFERENCE)) {
                assertTrue(allowed.contains(ConversationMood.choose(allowed, preference, () -> roll)));
            }
        }
    }

    @Test
    void rivalsTeaseMostAndFriendsWorryMostWhenBothAreAllowed() {
        Set<ConversationMood> allowed = EnumSet.allOf(ConversationMood.class);
        Map<ConversationMood, Integer> rival = new EnumMap<>(ConversationMood.class);
        Map<ConversationMood, Integer> friendly = new EnumMap<>(ConversationMood.class);
        for (int step = 0; step < 1000; step++) {
            double roll = step / 1000.0;
            rival.merge(ConversationMood.choose(allowed, ConversationMood.RIVAL_PREFERENCE, () -> roll), 1, Integer::sum);
            friendly.merge(ConversationMood.choose(allowed, ConversationMood.FRIENDLY_PREFERENCE, () -> roll), 1, Integer::sum);
        }

        assertTrue(rival.get(ConversationMood.TEASE) > rival.get(ConversationMood.WORRY));
        assertTrue(rival.get(ConversationMood.TEASE) > rival.get(ConversationMood.AGREE));
        assertTrue(friendly.get(ConversationMood.WORRY) > friendly.get(ConversationMood.TEASE));
        assertTrue(friendly.values().stream().allMatch(count -> count > 0), "every mood should stay possible");
    }

    @Test
    void anEmptyAllowedSetFallsBackToAgree() {
        assertEquals(ConversationMood.AGREE, ConversationMood.choose(EnumSet.noneOf(ConversationMood.class), ConversationMood.NEUTRAL_PREFERENCE, () -> 0.5));
    }
}
