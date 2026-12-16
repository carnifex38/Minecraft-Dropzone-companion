package com.dorosz.dropzone.ai.work;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecentFailuresTest {
    private static final long EXPIRY_MS = 15_000L;

    private final AtomicLong now = new AtomicLong(1_000L);
    private final RecentFailures<String> failures = new RecentFailures<>(EXPIRY_MS, now::get);

    @Test
    void aKeyThatWasNeverRecordedIsNotFailed() {
        assertFalse(failures.isRecentlyFailed("a"));
    }

    @Test
    void aRecordedKeyStaysFailedUntilTheExpiryWindowEnds() {
        failures.recordFailure("a");

        now.addAndGet(EXPIRY_MS - 1);
        assertTrue(failures.isRecentlyFailed("a"), "the key was forgotten before its window ended");

        now.addAndGet(1);
        assertFalse(failures.isRecentlyFailed("a"), "the key was still failed once its window had ended");
    }

    @Test
    void recordingAKeyAgainRestartsItsWindow() {
        failures.recordFailure("a");
        now.addAndGet(10_000L);
        failures.recordFailure("a");

        now.addAndGet(10_000L);
        assertTrue(failures.isRecentlyFailed("a"), "the second failure did not extend the window");

        now.addAndGet(5_000L);
        assertFalse(failures.isRecentlyFailed("a"), "the window outlived its second failure");
    }

    @Test
    void keysExpireIndependentlyOfEachOther() {
        failures.recordFailure("early");
        now.addAndGet(5_000L);
        failures.recordFailure("late");

        now.addAndGet(10_000L);
        assertFalse(failures.isRecentlyFailed("early"), "the earlier failure outlived its window");
        assertTrue(failures.isRecentlyFailed("late"), "the later failure expired with the earlier one");
    }

    @Test
    void forgetWhereDropsOnlyTheMatchingKeys() {
        failures.recordFailure("keep");
        failures.recordFailure("drop-1");
        failures.recordFailure("drop-2");

        failures.forgetWhere(key -> key.startsWith("drop"));

        assertTrue(failures.isRecentlyFailed("keep"), "a key the predicate did not match was forgotten");
        assertFalse(failures.isRecentlyFailed("drop-1"), "a matching key was kept");
        assertFalse(failures.isRecentlyFailed("drop-2"), "a matching key was kept");
    }

    @Test
    void clearForgetsEveryKey() {
        failures.recordFailure("a");
        failures.recordFailure("b");

        failures.clear();

        assertFalse(failures.isRecentlyFailed("a"));
        assertFalse(failures.isRecentlyFailed("b"));
    }

    @Test
    void uuidKeysTrackIndependentlyLikeHusbandryNeeds() {
        RecentFailures<UUID> animals = new RecentFailures<>(EXPIRY_MS, now::get);
        UUID cow = UUID.randomUUID();
        UUID sheep = UUID.randomUUID();

        animals.recordFailure(cow);

        assertTrue(animals.isRecentlyFailed(cow));
        assertFalse(animals.isRecentlyFailed(sheep), "a failure on one animal marked another");
    }
}
