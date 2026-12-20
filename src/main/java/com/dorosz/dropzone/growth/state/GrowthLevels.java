package com.dorosz.dropzone.growth.state;

public final class GrowthLevels {
    private static final int FIRST_CURVE_LAST_LEVEL = 16;
    private static final int SECOND_CURVE_LAST_LEVEL = 31;

    private GrowthLevels() {}

    public static int totalXpForLevel(int level) {
        if (level <= 0) {
            return 0;
        }
        if (level <= FIRST_CURVE_LAST_LEVEL) {
            return level * level + 6 * level;
        }
        if (level <= SECOND_CURVE_LAST_LEVEL) {
            return (5 * level * level - 81 * level + 720) / 2;
        }
        return (9 * level * level - 325 * level + 4440) / 2;
    }

    public static int levelForXp(int xp, int maxLevel) {
        int level = 0;
        while (level < maxLevel && totalXpForLevel(level + 1) <= xp) {
            level++;
        }
        return level;
    }

    public static int maxXp(int maxLevel) {
        return totalXpForLevel(maxLevel);
    }

    public static int xpIntoLevel(int xp, int maxLevel) {
        int level = levelForXp(xp, maxLevel);
        return xp - totalXpForLevel(level);
    }

    public static int xpForNextLevel(int xp, int maxLevel) {
        int level = levelForXp(xp, maxLevel);
        return level >= maxLevel ? 0 : totalXpForLevel(level + 1) - totalXpForLevel(level);
    }
}
