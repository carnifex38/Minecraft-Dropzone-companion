package com.dorosz.dropzone.social.notice;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticeFloorTest {
    @AfterEach
    void clean() {
        NoticeFloor.clearAll();
    }

    @Test
    void onlyOneCompanionSpeaksPerWindow() {
        UUID player = UUID.randomUUID();

        assertTrue(NoticeFloor.tryClaim(player, 1000L));
        assertFalse(NoticeFloor.tryClaim(player, 1000L + NoticeFloor.WINDOW_TICKS - 1L), "a second companion spoke inside the window");
        assertTrue(NoticeFloor.tryClaim(player, 1000L + NoticeFloor.WINDOW_TICKS), "the floor never opened again");
    }

    @Test
    void checkingTheFloorDoesNotClaimIt() {
        UUID player = UUID.randomUUID();

        assertTrue(NoticeFloor.isClear(player, 1000L));
        assertTrue(NoticeFloor.isClear(player, 1000L));
        assertTrue(NoticeFloor.tryClaim(player, 1000L));
        assertFalse(NoticeFloor.isClear(player, 1000L + NoticeFloor.WINDOW_TICKS - 1L));
        assertTrue(NoticeFloor.isClear(player, 1000L + NoticeFloor.WINDOW_TICKS));
        assertTrue(NoticeFloor.isClear(player, 10L), "a clock that moved backwards must not hold the floor");
    }

    @Test
    void playersDoNotShareAFloor() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertTrue(NoticeFloor.tryClaim(first, 500L));
        assertTrue(NoticeFloor.tryClaim(second, 500L));
    }

    @Test
    void clearingAPlayerFreesTheirFloor() {
        UUID player = UUID.randomUUID();
        NoticeFloor.tryClaim(player, 500L);

        NoticeFloor.clear(player);

        assertTrue(NoticeFloor.tryClaim(player, 501L));
    }

    @Test
    void aClockThatMovedBackwardsDoesNotLockTheFloorForever() {
        UUID player = UUID.randomUUID();
        NoticeFloor.tryClaim(player, 900000L);

        assertTrue(NoticeFloor.tryClaim(player, 10L));
    }
}
