package com.dorosz.dropzone.social.notice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NoticeDurationsTest {
    @Test
    void smallNumbersOfDaysAreWords() {
        assertEquals("a day", NoticeDurations.describeDays(1L));
        assertEquals("two days", NoticeDurations.describeDays(2L));
        assertEquals("seven days", NoticeDurations.describeDays(7L));
        assertEquals("ten days", NoticeDurations.describeDays(10L));
    }

    @Test
    void largerNumbersOfDaysAreDigits() {
        assertEquals("11 days", NoticeDurations.describeDays(11L));
        assertEquals("120 days", NoticeDurations.describeDays(120L));
    }

    @Test
    void zeroOrNegativeDaysStillReadAsADay() {
        assertEquals("a day", NoticeDurations.describeDays(0L));
        assertEquals("a day", NoticeDurations.describeDays(-4L));
    }
}
