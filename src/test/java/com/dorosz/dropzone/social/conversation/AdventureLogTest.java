package com.dorosz.dropzone.social.conversation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdventureLogTest {
    private final UUID teller = UUID.randomUUID();
    private final UUID hearer = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test
    void aWitnessCanTellAnAbsentCompanionAboutAnEvent() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 1000L, List.of(teller));

        AdventureEvent event = log.bestFor(teller, hearer, 1500L).orElseThrow();

        assertEquals("village", event.subject());
        assertEquals(AdventureEvent.Kind.PLACE, event.kind());
    }

    @Test
    void aCompanionWhoWasThereIsNeverTold() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 1000L, List.of(teller, hearer));

        assertTrue(log.bestFor(teller, hearer, 1500L).isEmpty());
    }

    @Test
    void aCompanionWhoWasNotThereCannotTellIt() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 1000L, List.of(teller));

        assertTrue(log.bestFor(other, hearer, 1500L).isEmpty());
    }

    @Test
    void anEventIsNotRetoldToACompanionWhoAlreadyHeardIt() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 1000L, List.of(teller));
        long id = log.bestFor(teller, hearer, 1500L).orElseThrow().id();

        log.markHeard(id, List.of(hearer));

        assertTrue(log.bestFor(teller, hearer, 1500L).isEmpty());
        assertTrue(log.bestFor(teller, other, 1500L).isPresent(), "somebody else who missed it can still be told");
    }

    @Test
    void overhearingMarksOnlyThoseWhoWereAbsent() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 1000L, List.of(teller));
        long id = log.bestFor(teller, hearer, 1500L).orElseThrow().id();

        log.markHeardByAbsentees(id, List.of(teller, hearer, other));

        AdventureEvent event = log.bestFor(teller, UUID.randomUUID(), 1500L).orElseThrow();
        assertTrue(event.wasToldTo(hearer));
        assertTrue(event.wasToldTo(other));
        assertFalse(event.wasToldTo(teller));
    }

    @Test
    void anEventExpiresAfterTwoDaysAndIsNotToldFromTheFuture() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 1000L, List.of(teller));

        assertTrue(log.bestFor(teller, hearer, 1000L + AdventureLog.MAX_AGE_TICKS).isPresent());
        assertTrue(log.bestFor(teller, hearer, 1001L + AdventureLog.MAX_AGE_TICKS).isEmpty());
        assertTrue(log.bestFor(teller, hearer, 500L).isEmpty(), "a clock that moved backwards must not retell the future");
    }

    @Test
    void aFallIsNeverRetoldToTheCompanionWhoFell() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.FALL, 2, "Mia", Optional.of(hearer), 1000L, List.of(teller));

        assertTrue(log.bestFor(teller, hearer, 1100L).isEmpty());
        assertTrue(log.bestFor(teller, other, 1100L).isPresent());
    }

    @Test
    void aFallIsNeverRetoldByTheCompanionWhoFell() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.FALL, 2, "Rin", Optional.of(teller), 1000L, List.of(teller));

        assertTrue(log.bestFor(teller, hearer, 1100L).isEmpty());
    }

    @Test
    void theMostImportantEventIsToldFirstAndTheNewestBreaksTies() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 1, "jungle", Optional.empty(), 1000L, List.of(teller));
        log.record(AdventureEvent.Kind.PLACE, 3, "stronghold", Optional.empty(), 2000L, List.of(teller));
        log.record(AdventureEvent.Kind.SCARE, 4, "Peter", Optional.empty(), 3000L, List.of(teller));
        log.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), 4000L, List.of(teller));

        assertEquals("Peter", log.bestFor(teller, hearer, 5000L).orElseThrow().subject());
        log.markHeard(log.bestFor(teller, hearer, 5000L).orElseThrow().id(), List.of(hearer));
        assertEquals("village", log.bestFor(teller, hearer, 5000L).orElseThrow().subject());
    }

    @Test
    void theSameStoryWithinTheMergeWindowIsOneEventWithAllItsWitnesses() {
        AdventureLog log = new AdventureLog();
        log.record(AdventureEvent.Kind.PLACE, 1, "jungle", Optional.empty(), 1000L, List.of(teller));
        log.record(AdventureEvent.Kind.PLACE, 1, "jungle", Optional.empty(), 1000L + AdventureLog.MERGE_WINDOW_TICKS - 1L, List.of(other));

        assertEquals(1, log.size());
        assertTrue(log.bestFor(other, hearer, 2000L).isPresent());
        assertTrue(log.bestFor(teller, other, 2000L).isEmpty(), "other became a witness by the merge");

        log.record(AdventureEvent.Kind.PLACE, 1, "jungle", Optional.empty(), 1000L + AdventureLog.MERGE_WINDOW_TICKS, List.of(hearer));
        assertEquals(2, log.size());
    }

    @Test
    void theLogKeepsOnlyTheNewestEvents() {
        AdventureLog log = new AdventureLog();
        for (int i = 0; i < AdventureLog.CAPACITY + 5; i++) {
            log.record(AdventureEvent.Kind.PLACE, 1, "place " + i, Optional.empty(), 1000L + i * AdventureLog.MERGE_WINDOW_TICKS, List.of(teller));
        }

        assertEquals(AdventureLog.CAPACITY, log.size());
    }
}
