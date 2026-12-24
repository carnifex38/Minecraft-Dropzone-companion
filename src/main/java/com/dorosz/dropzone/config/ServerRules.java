package com.dorosz.dropzone.config;

import com.dorosz.dropzone.entity.WorkJob;

public final class ServerRules {
    public static final int MOST_FOLLOWERS_THE_WHEEL_HOLDS = 3;
    public static final int FEWEST_FOLLOWERS = 1;
    public static final int NO_COMPANION_LIMIT = 0;
    public static final int HIGHEST_COMPANION_LIMIT = 1000;

    public static final int TICKS_PER_SECOND = 20;
    public static final int TICKS_PER_GAME_DAY = 24000;
    public static final int SUMMON_WAIT_WITH_HOME_SECONDS = 60;
    public static final int SUMMON_WAIT_WITHOUT_HOME_SECONDS = 120;
    public static final int LONGEST_SUMMON_WAIT_SECONDS = 3600;
    public static final double HIGHEST_DAMAGE_MULTIPLIER = 10.0;
    public static final double HIGHEST_EXPERIENCE_RATE = 10.0;
    public static final int NO_BOUTS_OF_THEIR_OWN = 0;
    public static final int DAYS_BETWEEN_BOUTS_OF_THEIR_OWN = 2;
    public static final int MOST_DAYS_BETWEEN_BOUTS_OF_THEIR_OWN = 100;

    private ServerRules() {}

    public static int ticksOf(int seconds) {
        return Math.max(0, seconds) * TICKS_PER_SECOND;
    }

    public static float scaledDamage(float damage, double multiplier) {
        return (float) Math.max(0.0, damage * Math.max(0.0, multiplier));
    }

    public static int scaledExperience(int experience, double rate) {
        if (experience <= 0 || rate <= 0.0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, Math.round(experience * rate)));
    }

    public static int radiusWithin(int radius, int smallest, int largestAllowed) {
        return Math.max(smallest, Math.min(Math.max(smallest, largestAllowed), radius));
    }

    public static boolean sparOnTheirOwn(int daysBetweenBouts) {
        return daysBetweenBouts > NO_BOUTS_OF_THEIR_OWN;
    }

    public static int oneChanceInThisManyChecksOfABoutOfTheirOwn(int daysBetweenBouts, int ticksBetweenChecks) {
        return Math.max(1, Math.max(1, daysBetweenBouts) * TICKS_PER_GAME_DAY / Math.max(1, ticksBetweenChecks));
    }

    public static int followerLimit(int configured) {
        return Math.max(FEWEST_FOLLOWERS, Math.min(MOST_FOLLOWERS_THE_WHEEL_HOLDS, configured));
    }

    public static boolean mayClaimAnother(int companionsOwned, int configuredLimit) {
        return configuredLimit <= NO_COMPANION_LIMIT || companionsOwned < configuredLimit;
    }

    public static String jobSwitchName(WorkJob job) {
        String[] words = job.name().toLowerCase(java.util.Locale.ROOT).split("_");
        StringBuilder key = new StringBuilder(words[0]);
        for (int index = 1; index < words.length; index++) {
            key.append(Character.toUpperCase(words[index].charAt(0))).append(words[index].substring(1));
        }
        return key.toString();
    }
}
