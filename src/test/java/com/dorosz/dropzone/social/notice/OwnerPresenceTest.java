package com.dorosz.dropzone.social.notice;

import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnerPresenceTest {
    private static final double CLOSE = OwnerPresence.ARRIVAL_BLOCKS - 1.0D;
    private static final double AWAY = OwnerPresence.DEPARTURE_BLOCKS + 1.0D;
    private static final double BETWEEN = (OwnerPresence.ARRIVAL_BLOCKS + OwnerPresence.DEPARTURE_BLOCKS) / 2.0D;

    @Test
    void theFirstSightingOfAnOwnerIsNotAnArrival() {
        NoticeLedger ledger = new NoticeLedger();
        OwnerPresence presence = new OwnerPresence();

        OptionalLong arrival = presence.observe(ledger, CLOSE, 1000L);

        assertTrue(arrival.isEmpty(), "a fresh companion greeted its owner as if they had been away");
        assertEquals(1000L, ledger.lastPresentTick());
    }

    @Test
    void comingBackFromBeyondTheDepartureDistanceReportsTheAbsence() {
        NoticeLedger ledger = new NoticeLedger();
        OwnerPresence presence = new OwnerPresence();
        presence.observe(ledger, CLOSE, 1000L);
        presence.observe(ledger, CLOSE, 1040L);
        presence.observe(ledger, AWAY, 1080L);
        presence.observe(ledger, AWAY, 5000L);

        OptionalLong arrival = presence.observe(ledger, CLOSE, 9000L);

        assertEquals(OptionalLong.of(9000L - 1040L), arrival);
        assertEquals(9000L, ledger.lastPresentTick());
    }

    @Test
    void hoveringBetweenTheTwoDistancesNeverCountsAsLeavingOrArriving() {
        NoticeLedger ledger = new NoticeLedger();
        OwnerPresence presence = new OwnerPresence();
        presence.observe(ledger, CLOSE, 100L);

        OptionalLong whilePresent = presence.observe(ledger, BETWEEN, 5000L);
        presence.observe(ledger, AWAY, 5040L);
        OptionalLong whileAway = presence.observe(ledger, BETWEEN, 9000L);

        assertTrue(whilePresent.isEmpty());
        assertTrue(whileAway.isEmpty(), "an owner who was still too far to be considered back was greeted");
        assertEquals(5000L, ledger.lastPresentTick(), "an owner at middling range counted as present while away");
    }

    @Test
    void anOwnerWhoStaysWithinTheDepartureDistanceKeepsTheCompanionFromBeingLonely() {
        NoticeLedger ledger = new NoticeLedger();
        OwnerPresence presence = new OwnerPresence();
        presence.observe(ledger, CLOSE, 100L);

        presence.observe(ledger, BETWEEN, 20000L);

        assertEquals(20000L, ledger.lastPresentTick());
        assertTrue(presence.observe(ledger, CLOSE, 20040L).isEmpty());
    }

    @Test
    void aReloadedCompanionReportsTheAbsenceItSavedAcross() {
        NoticeLedger saved = new NoticeLedger();
        saved.markPresent(4000L);
        NoticeLedger restored = new NoticeLedger();
        restored.restore(saved.toArray());
        OwnerPresence presence = new OwnerPresence();

        OptionalLong arrival = presence.observe(restored, CLOSE, 100000L);

        assertEquals(OptionalLong.of(96000L), arrival);
    }

    @Test
    void anOwnerInAnotherDimensionOrOfflineIsInfinitelyFar() {
        NoticeLedger ledger = new NoticeLedger();
        OwnerPresence presence = new OwnerPresence();
        presence.observe(ledger, CLOSE, 100L);

        presence.observe(ledger, Double.POSITIVE_INFINITY, 140L);
        OptionalLong arrival = presence.observe(ledger, CLOSE, 30000L);

        assertEquals(OptionalLong.of(30000L - 100L), arrival);
    }

    @Test
    void aClockThatMovedBackwardsIsNotAnAbsence() {
        NoticeLedger ledger = new NoticeLedger();
        ledger.markPresent(90000L);
        OwnerPresence presence = new OwnerPresence();

        OptionalLong arrival = presence.observe(ledger, CLOSE, 500L);

        assertTrue(arrival.isEmpty());
    }
}
