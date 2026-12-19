package com.dorosz.dropzone.social.conversation;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActivityWindowTest {
    @AfterEach
    void clean() {
        OwnerActivity.clearAll();
    }

    @Test
    void anEmptyWindowCountsNothing() {
        assertEquals(0, new ActivityWindow(600L, 20).total(5000L));
    }

    @Test
    void countsAddedInsideTheWindowAreSummed() {
        ActivityWindow window = new ActivityWindow(600L, 20);
        for (int i = 0; i < 30; i++) {
            window.add(1000L + i);
        }
        window.add(5000L);

        assertEquals(31, window.total(6000L));
    }

    @Test
    void countsOlderThanTheWindowDropOut() {
        ActivityWindow window = new ActivityWindow(600L, 20);
        window.add(0L);
        window.add(100L);

        assertEquals(2, window.total(11999L));
        assertEquals(0, window.total(12000L));
    }

    @Test
    void aReusedBucketStartsOverInsteadOfAddingToTheOldCount() {
        ActivityWindow window = new ActivityWindow(600L, 20);
        window.add(0L);
        window.add(12000L);

        assertEquals(1, window.total(12000L));
    }

    @Test
    void aClockThatMovedBackwardsDoesNotCountTheFuture() {
        ActivityWindow window = new ActivityWindow(600L, 20);
        window.add(900000L);

        assertEquals(0, window.total(10L));
    }

    @Test
    void ownersAreCountedSeparatelyAndCanBeCleared() {
        UUID digger = UUID.randomUUID();
        UUID bystander = UUID.randomUUID();
        for (int i = 0; i < 5; i++) {
            OwnerActivity.recordBlockBroken(digger, 1000L);
        }

        assertEquals(5, OwnerActivity.blocksBrokenRecently(digger, 1200L));
        assertEquals(0, OwnerActivity.blocksBrokenRecently(bystander, 1200L));
        OwnerActivity.clear(digger);
        assertEquals(0, OwnerActivity.blocksBrokenRecently(digger, 1200L));
    }
}
