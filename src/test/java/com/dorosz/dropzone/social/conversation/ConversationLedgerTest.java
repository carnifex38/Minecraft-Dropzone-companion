package com.dorosz.dropzone.social.conversation;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationLedgerTest {
    @AfterEach
    void clean() {
        ConversationBook.clearAll();
    }

    @Test
    void aFreshLedgerIsOpenAndCoolsNothing() {
        ConversationLedger ledger = new ConversationLedger();

        assertTrue(ledger.isOpen(0L));
        for (ConversationTopic topic : ConversationTopic.values()) {
            assertFalse(ledger.isCoolingDown(topic, 0L));
        }
    }

    @Test
    void anExchangeClosesTheLedgerForTheGapOnly() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.OWNER_HURT, "", 1000L);

        assertFalse(ledger.isOpen(1000L));
        assertFalse(ledger.isOpen(1000L + ConversationLedger.EXCHANGE_GAP_TICKS - 1L));
        assertTrue(ledger.isOpen(1000L + ConversationLedger.EXCHANGE_GAP_TICKS));
    }

    @Test
    void anExchangeWithoutATopicClosesTheLedgerToo() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordExchange(500L);

        assertFalse(ledger.isOpen(501L));
        assertFalse(ledger.isCoolingDown(ConversationTopic.OWNER_HURT, 501L));
    }

    @Test
    void aTopicCoolsDownForItsOwnCooldownAndNoOtherTopicDoes() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.OWNER_HURT, "", 1000L);

        assertTrue(ledger.isCoolingDown(ConversationTopic.OWNER_HURT, 1000L + ConversationTopic.OWNER_HURT.cooldownTicks() - 1L));
        assertFalse(ledger.isCoolingDown(ConversationTopic.OWNER_HURT, 1000L + ConversationTopic.OWNER_HURT.cooldownTicks()));
        assertFalse(ledger.isCoolingDown(ConversationTopic.OWNER_HUNGRY, 1001L));
    }

    @Test
    void aNovelPlaceIsNotRepeatedUntilTheSubjectChangesOrTheResetPasses() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.AREA_BIOME, "minecraft:plains", 1000L);

        assertTrue(ledger.repeatsRecentSubject(ConversationTopic.AREA_BIOME, "minecraft:plains", 5000L));
        assertFalse(ledger.repeatsRecentSubject(ConversationTopic.AREA_BIOME, "minecraft:desert", 5000L));
        assertFalse(ledger.repeatsRecentSubject(ConversationTopic.AREA_BIOME, "minecraft:plains", 1000L + ConversationLedger.SAME_SUBJECT_RESET_TICKS));
    }

    @Test
    void aTopicWithoutNoveltyNeverCountsAsARepeatedSubject() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.AREA_WEATHER, "RAIN", 1000L);

        assertFalse(ledger.repeatsRecentSubject(ConversationTopic.AREA_WEATHER, "RAIN", 1001L));
    }

    @Test
    void aClockThatMovedBackwardsDoesNotLockTheLedger() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.OWNER_HURT, "", 900000L);

        assertTrue(ledger.isOpen(10L));
        assertFalse(ledger.isCoolingDown(ConversationTopic.OWNER_HURT, 10L));
    }

    @Test
    void theBookKeepsOneLedgerPerOwnerUntilCleared() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        ConversationLedger ledger = ConversationBook.of(first);

        assertSame(ledger, ConversationBook.of(first));
        assertNotSame(ledger, ConversationBook.of(second));
        ConversationBook.clear(first);
        assertNotSame(ledger, ConversationBook.of(first));
    }

    @Test
    void clearingAnOwnerAlsoForgetsTheirAdventures() {
        UUID owner = UUID.randomUUID();
        AdventureLog log = ConversationBook.adventuresOf(owner);
        log.record(AdventureEvent.Kind.PLACE, 1, "jungle", java.util.Optional.empty(), 1000L, java.util.List.of(owner));

        assertSame(log, ConversationBook.adventuresOf(owner));
        assertEquals(1, ConversationBook.adventuresOf(owner).size());
        ConversationBook.clear(owner);
        assertEquals(0, ConversationBook.adventuresOf(owner).size());
    }
}
