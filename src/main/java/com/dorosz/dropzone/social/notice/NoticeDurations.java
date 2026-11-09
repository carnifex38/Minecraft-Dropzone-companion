package com.dorosz.dropzone.social.notice;

public final class NoticeDurations {
    private static final String[] DAY_PHRASES = {
            "a day", "a day", "two days", "three days", "four days", "five days",
            "six days", "seven days", "eight days", "nine days", "ten days"
    };

    private NoticeDurations() {}

    public static String describeDays(long days) {
        if (days < DAY_PHRASES.length) {
            return DAY_PHRASES[(int) Math.max(days, 0L)];
        }
        return days + " days";
    }
}
