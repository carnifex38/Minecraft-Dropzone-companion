package com.dorosz.dropzone.compat.epicfight;

public final class AttackMovePhases {
    public static final int ANTICIPATION = 1;
    public static final int CONTACT = 2;
    public static final int RECOVERY = 3;

    private AttackMovePhases() {}

    public static boolean isSwingingTowardsContact(int phase) {
        return phase == ANTICIPATION || phase == CONTACT;
    }

    public static boolean contactJustEnded(int phaseLastTick, int phaseNow) {
        return isSwingingTowardsContact(phaseLastTick) && phaseNow == RECOVERY;
    }

    public static boolean owesTheAimedTargetAHit(
            boolean theWeaponAlreadyReachedIt, int creaturesStruckByThisSwing, int creaturesOneSwingMayStrike, boolean stillWithinTheCompanionsReach) {
        return !theWeaponAlreadyReachedIt && creaturesStruckByThisSwing < creaturesOneSwingMayStrike && stillWithinTheCompanionsReach;
    }
}
