package com.dorosz.dropzone.growth.data;

public record GrowthRules(boolean enabled, int maxLevel, double orbShare, int orbShareRadius, double maxDamageReduction, double maxDamageBonus) {
    public static final double DEFAULT_MAX_DAMAGE_BONUS = 1.0D;
    public static final double MAX_DAMAGE_BONUS_LIMIT = 10.0D;

    public GrowthRules(boolean enabled, int maxLevel, double orbShare, int orbShareRadius, double maxDamageReduction) {
        this(enabled, maxLevel, orbShare, orbShareRadius, maxDamageReduction, DEFAULT_MAX_DAMAGE_BONUS);
    }

    public static final int SUPPORTED_FORMAT = 1;
    public static final int MAX_LEVEL_LIMIT = 100;
    public static final int MAX_RADIUS_LIMIT = 256;
    public static final double MAX_DAMAGE_REDUCTION_LIMIT = 0.95D;

    public static final GrowthRules DEFAULT = new GrowthRules(true, 50, 0.5D, 32, 0.6D);
    public static final GrowthRules DISABLED = new GrowthRules(false, 50, 0.5D, 32, 0.6D);

    public boolean isWithinLimits() {
        return this.maxLevel >= 1 && this.maxLevel <= MAX_LEVEL_LIMIT
                && Double.isFinite(this.orbShare) && this.orbShare >= 0.0D && this.orbShare <= 1.0D
                && this.orbShareRadius >= 0 && this.orbShareRadius <= MAX_RADIUS_LIMIT
                && Double.isFinite(this.maxDamageReduction) && this.maxDamageReduction >= 0.0D
                && this.maxDamageReduction <= MAX_DAMAGE_REDUCTION_LIMIT
                && Double.isFinite(this.maxDamageBonus) && this.maxDamageBonus >= 0.0D
                && this.maxDamageBonus <= MAX_DAMAGE_BONUS_LIMIT;
    }
}
