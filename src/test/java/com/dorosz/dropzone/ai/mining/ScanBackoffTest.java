package com.dorosz.dropzone.ai.mining;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanBackoffTest {
    private record Key(int stage) {}

    @Test
    void aFreshBackoffNeverWaits() {
        ScanBackoff backoff = new ScanBackoff();

        assertFalse(backoff.isWaiting(new Key(0), 0L), "a backoff that was never blocked should let the first scan run");
    }

    @Test
    void waitsExactlyUntilTheRetryTickForTheBlockedKey() {
        ScanBackoff backoff = new ScanBackoff();

        backoff.blockUntil(new Key(0), 140L);

        assertTrue(backoff.isWaiting(new Key(0), 100L), "the scan was allowed again right after it came back blocked");
        assertTrue(backoff.isWaiting(new Key(0), 139L), "the scan was allowed again before the retry tick");
        assertFalse(backoff.isWaiting(new Key(0), 140L), "the scan was still held back on the retry tick itself");
        assertFalse(backoff.isWaiting(new Key(0), 500L), "the scan was still held back long after the retry tick");
    }

    @Test
    void aDifferentKeyIsNeverHeldBackByAnotherKeysBlock() {
        ScanBackoff backoff = new ScanBackoff();

        backoff.blockUntil(new Key(0), 140L);

        assertFalse(backoff.isWaiting(new Key(1), 100L), "a scan for a new floor, layer, phase, or settings version waited on a block that belonged to another one");
    }

    @Test
    void clearingLetsTheNextScanRunAtOnce() {
        ScanBackoff backoff = new ScanBackoff();
        backoff.blockUntil(new Key(0), 140L);

        backoff.clear();

        assertFalse(backoff.isWaiting(new Key(0), 100L), "a cleared backoff still held the scan back");
    }

    @Test
    void onlyTheFirstBlockedScanOfAStreakStartsANewStreak() {
        ScanBackoff backoff = new ScanBackoff();

        assertTrue(backoff.blockUntil(new Key(0), 40L), "the first blocked scan should start a streak");
        assertFalse(backoff.blockUntil(new Key(0), 80L), "a repeat of the same blocked scan after its window should continue the streak");
        assertTrue(backoff.blockUntil(new Key(1), 120L), "a blocked scan under a different key should start a new streak");
    }

    @Test
    void aClearedStreakStartsAgainOnTheNextBlockedScan() {
        ScanBackoff backoff = new ScanBackoff();
        backoff.blockUntil(new Key(0), 40L);
        backoff.clear();

        assertTrue(backoff.blockUntil(new Key(0), 80L), "a blocked scan after the site was cleared or found work should start a new streak");
    }

    @Test
    void aRepeatedBlockMovesTheRetryTickForward() {
        ScanBackoff backoff = new ScanBackoff();
        backoff.blockUntil(new Key(0), 40L);

        backoff.blockUntil(new Key(0), 80L);

        assertTrue(backoff.isWaiting(new Key(0), 79L), "the second blocked scan did not extend the wait");
        assertFalse(backoff.isWaiting(new Key(0), 80L), "the second blocked scan held the scan back past its own retry tick");
    }
}
