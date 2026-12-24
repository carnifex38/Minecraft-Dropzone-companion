package com.dorosz.dropzone.compat.epicfight;

public final class CompanionBodyMotion {
    static final double MOVING_BLOCKS_PER_TICK = 0.02D;
    static final double RUN_STARTS_ABOVE_BLOCKS_PER_TICK = 0.24D;
    static final double RUN_ENDS_BELOW_BLOCKS_PER_TICK = 0.21D;
    static final double FALLING_BLOCKS_PER_TICK = 0.5D;

    private CompanionBodyMotion() {}

    public enum Body {
        DEFEATED,
        ASLEEP,
        RIDING_A_MOUNT,
        SEATED_IN_A_VEHICLE,
        CLIMBING,
        AFLOAT,
        FALLING,
        RUNNING,
        WALKING,
        STANDING
    }

    public enum Hands {
        FOLLOWING_THE_BODY,
        GUARDING,
        DRAWING_A_BOW,
        LOADING_A_CROSSBOW,
        AIMING_A_LOADED_CROSSBOW,
        DRINKING,
        EATING,
        SWINGING
    }

    public enum ItemInUse {
        NOTHING,
        SHIELD,
        BOW,
        CROSSBOW,
        DRINK,
        FOOD,
        SOMETHING_ELSE
    }

    public record BodySnapshot(
            boolean defeated,
            boolean asleep,
            boolean riding,
            boolean ridingALivingMount,
            boolean onGround,
            boolean onClimbable,
            boolean inLiquid,
            boolean knockedIntoTheAir,
            double blocksFallenThisTick,
            boolean underWay,
            double usualBlocksPerTick,
            boolean wasRunning
    ) {}

    public record HandsSnapshot(
            boolean defeated,
            boolean asleep,
            ItemInUse itemInUse,
            boolean holdsALoadedCrossbow,
            boolean swingingAnArm
    ) {}

    public static Body bodyOf(BodySnapshot snapshot) {
        if (snapshot.defeated()) {
            return Body.DEFEATED;
        }
        if (snapshot.asleep()) {
            return Body.ASLEEP;
        }
        if (snapshot.riding()) {
            return snapshot.ridingALivingMount() ? Body.RIDING_A_MOUNT : Body.SEATED_IN_A_VEHICLE;
        }
        if (!snapshot.onGround() && snapshot.onClimbable()) {
            return Body.CLIMBING;
        }
        if (!snapshot.onGround() && snapshot.inLiquid()) {
            return Body.AFLOAT;
        }
        if (!snapshot.onGround() && (snapshot.knockedIntoTheAir() || snapshot.blocksFallenThisTick() > FALLING_BLOCKS_PER_TICK)) {
            return Body.FALLING;
        }
        if (!snapshot.underWay()) {
            return Body.STANDING;
        }
        return isRunning(snapshot.usualBlocksPerTick(), snapshot.wasRunning()) ? Body.RUNNING : Body.WALKING;
    }

    public static boolean isRunning(double usualBlocksPerTick, boolean wasRunning) {
        double threshold = wasRunning ? RUN_ENDS_BELOW_BLOCKS_PER_TICK : RUN_STARTS_ABOVE_BLOCKS_PER_TICK;
        return usualBlocksPerTick > threshold;
    }

    public static Hands handsOf(HandsSnapshot snapshot) {
        if (snapshot.defeated() || snapshot.asleep()) {
            return Hands.FOLLOWING_THE_BODY;
        }
        switch (snapshot.itemInUse()) {
            case SHIELD:
                return Hands.GUARDING;
            case BOW:
                return Hands.DRAWING_A_BOW;
            case CROSSBOW:
                return Hands.LOADING_A_CROSSBOW;
            case DRINK:
                return Hands.DRINKING;
            case FOOD:
                return Hands.EATING;
            default:
                break;
        }
        if (snapshot.holdsALoadedCrossbow()) {
            return Hands.AIMING_A_LOADED_CROSSBOW;
        }
        return snapshot.swingingAnArm() ? Hands.SWINGING : Hands.FOLLOWING_THE_BODY;
    }
}
