package com.dorosz.dropzone.growth.effect;

public final class DamageComposition {
    private DamageComposition() {}

    public static double dealtMultiplier(double summedBonus) {
        return 1.0D + Math.max(0.0D, summedBonus);
    }

    public static double cappedBonus(double summedBonus, double maxBonus) {
        return Math.min(Math.max(0.0D, summedBonus), Math.max(0.0D, maxBonus));
    }

    public static double takenMultiplier(double summedReduction, double maxReduction) {
        double capped = Math.min(Math.max(0.0D, summedReduction), Math.max(0.0D, maxReduction));
        return 1.0D - capped;
    }

    public static boolean isLethal(float damage, float health, float absorption) {
        return damage - absorption >= health;
    }

    public static float damageLeavingHealth(float health, float absorption, double leaveHealth) {
        return (float) Math.max(0.0D, health - leaveHealth) + absorption;
    }
}
