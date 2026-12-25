package com.dorosz.dropzone.social;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DailyGiftAllowanceTest {
    @Test
    void fiveGiftsCountInADayAndTheSixthDoesNot() {
        DailyGiftAllowance allowance = new DailyGiftAllowance();
        for (int gift = 0; gift < DailyGiftAllowance.GIFTS_THAT_RAISE_THE_BOND_EACH_DAY; gift++) {
            assertTrue(allowance.hasRoomOn(3L));
            allowance.countOneOn(3L);
        }
        assertFalse(allowance.hasRoomOn(3L));
        assertEquals(0, allowance.leftOn(3L));
    }

    @Test
    void aNewDayGivesTheWholeAllowanceBack() {
        DailyGiftAllowance allowance = new DailyGiftAllowance();
        for (int gift = 0; gift < DailyGiftAllowance.GIFTS_THAT_RAISE_THE_BOND_EACH_DAY; gift++) {
            allowance.countOneOn(3L);
        }
        assertTrue(allowance.hasRoomOn(4L));
        assertEquals(DailyGiftAllowance.GIFTS_THAT_RAISE_THE_BOND_EACH_DAY, allowance.leftOn(4L));
        allowance.countOneOn(4L);
        assertEquals(DailyGiftAllowance.GIFTS_THAT_RAISE_THE_BOND_EACH_DAY - 1, allowance.leftOn(4L));
    }

    @Test
    void theDayTurnsOverEveryTwentyFourThousandTicks() {
        assertEquals(0L, DailyGiftAllowance.dayOf(23999L));
        assertEquals(1L, DailyGiftAllowance.dayOf(24000L));
    }

    @Test
    void aRestoredAllowanceRemembersWhatWasCounted() {
        DailyGiftAllowance allowance = new DailyGiftAllowance();
        allowance.restore(7L, DailyGiftAllowance.GIFTS_THAT_RAISE_THE_BOND_EACH_DAY);
        assertFalse(allowance.hasRoomOn(7L));
        assertTrue(allowance.hasRoomOn(8L));
    }
}
