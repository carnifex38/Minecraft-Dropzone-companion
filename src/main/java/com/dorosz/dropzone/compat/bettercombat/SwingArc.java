package com.dorosz.dropzone.compat.bettercombat;

public final class SwingArc {
    public static final double NARROW_HALF_ANGLE_DEGREES = 20.0D;
    public static final double SIDEWAYS_SLASH_HEIGHT_MARGIN = 1.0D;

    private SwingArc() {}

    public static double halfAngleDegrees(boolean sweepsSideways, double arcDegrees) {
        if (!sweepsSideways || arcDegrees <= 0.0D) {
            return NARROW_HALF_ANGLE_DEGREES;
        }
        return Math.min(180.0D, Math.max(NARROW_HALF_ANGLE_DEGREES, arcDegrees / 2.0D));
    }

    public static boolean covers(double aimX, double aimZ, double offsetX, double offsetZ, double targetHalfWidth, double halfAngleDegrees) {
        double distance = Math.hypot(offsetX, offsetZ);
        if (distance <= targetHalfWidth || halfAngleDegrees >= 180.0D) {
            return true;
        }
        double aimLength = Math.hypot(aimX, aimZ);
        if (aimLength < 1.0E-6D) {
            return true;
        }
        double cosine = (aimX * offsetX + aimZ * offsetZ) / (aimLength * distance);
        double bearingDegrees = Math.toDegrees(Math.acos(Math.max(-1.0D, Math.min(1.0D, cosine))));
        double widthAllowanceDegrees = Math.toDegrees(Math.asin(Math.min(1.0D, Math.max(0.0D, targetHalfWidth) / distance)));
        return bearingDegrees <= halfAngleDegrees + widthAllowanceDegrees;
    }

    public static boolean sidewaysSlashReachesHeight(double attackerFeetY, double attackerEyeY, double targetBottomY, double targetTopY) {
        return targetTopY >= attackerFeetY - SIDEWAYS_SLASH_HEIGHT_MARGIN && targetBottomY <= attackerEyeY + SIDEWAYS_SLASH_HEIGHT_MARGIN;
    }

    public static float damageShare(int targetsHit, int extraTargetsForFullPenalty, float fullPenalty, double penaltyForgiven) {
        int extraTargets = Math.max(0, targetsHit - 1);
        if (extraTargets == 0 || fullPenalty <= 0.0F) {
            return 1.0F;
        }
        float reached = extraTargetsForFullPenalty <= 0 ? 1.0F : Math.min(1.0F, extraTargets / (float) extraTargetsForFullPenalty);
        double kept = 1.0D - Math.max(0.0D, Math.min(1.0D, penaltyForgiven));
        return (float) (1.0D - Math.min(1.0F, fullPenalty) * reached * kept);
    }
}
