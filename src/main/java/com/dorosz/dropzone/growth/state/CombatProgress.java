package com.dorosz.dropzone.growth.state;

public record CombatProgress(int totalXp, int level, int maxLevel, int xpIntoLevel, int xpForNextLevel) {
    public static CombatProgress of(int totalXp, int maxLevel) {
        int clamped = Math.max(0, Math.min(totalXp, GrowthLevels.maxXp(maxLevel)));
        return new CombatProgress(
                clamped,
                GrowthLevels.levelForXp(clamped, maxLevel),
                maxLevel,
                GrowthLevels.xpIntoLevel(clamped, maxLevel),
                GrowthLevels.xpForNextLevel(clamped, maxLevel)
        );
    }

    public boolean atMaxLevel() {
        return this.level >= this.maxLevel;
    }

    public double fractionToNextLevel() {
        return this.atMaxLevel() || this.xpForNextLevel <= 0 ? 1.0D : (double) this.xpIntoLevel / this.xpForNextLevel;
    }
}
