package com.dorosz.dropzone.config;

import com.dorosz.dropzone.entity.WorkJob;

public final class ServerRules {
    public static final int MOST_FOLLOWERS_THE_WHEEL_HOLDS = 3;
    public static final int FEWEST_FOLLOWERS = 1;
    public static final int NO_COMPANION_LIMIT = 0;
    public static final int HIGHEST_COMPANION_LIMIT = 1000;

    private ServerRules() {}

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
