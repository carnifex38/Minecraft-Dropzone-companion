package com.dorosz.dropzone.compat.epicfight;

import java.util.function.IntToDoubleFunction;

public final class SpecialMoveRules {
    public enum Timing {
        QUICK,
        SLOW,
        CHARGED
    }

    public enum ChargeStep {
        HOLD,
        RELEASE,
        INTERRUPTED,
        GIVEN_UP
    }

    public record Situation(
            double blocksToTheEnemy, double blocksTheEnemyClosesEachTick, boolean enemyIsReeling, int enemiesInsideTheSweep, int enemiesWithinReach) {}

    public static final int LANDED_HITS_THAT_EARN_A_SPECIAL_MOVE = 5;
    public static final long TICKS_BETWEEN_SPECIAL_MOVES = 160L;
    public static final double NEAREST_A_CHARGE_BEGINS_FROM = 4.0D;
    public static final double FURTHEST_A_CHARGE_BEGINS_FROM = 7.0D;
    public static final double BLOCKS_AN_ENEMY_COVERS_DURING_A_SLOW_WIND_UP = 1.5D;
    public static final double SLOWEST_APPROACH_THAT_COUNTS_AS_CLOSING = 0.03D;
    public static final int ENEMIES_THAT_MAKE_A_QUICK_MOVE_WORTH_IT = 2;
    public static final int SHORTEST_CHARGE_TICKS = 6;
    public static final int TICKS_A_QUICK_CHARGE_IS_HELD = 15;
    public static final double BLOCKS_BEYOND_ITS_REACH_A_QUICK_CHARGE_MAY_BEGIN = 0.5D;
    public static final long TICKS_BEFORE_ANOTHER_TRY_AFTER_AN_INTERRUPTED_CHARGE = 40L;
    public static final int FULL_CHARGE_TICKS = 30;
    public static final int LONGEST_A_CHARGE_IS_HELD_TICKS = 60;
    public static final double SLOW_DOWN_AT_FULL_CHARGE = 0.8D;
    public static final double BLOCKS_BEYOND_WHICH_A_CHARGE_HAS_NO_ENEMY = 10.0D;
    public static final double DEGREES_EITHER_SIDE_A_SWEEP_COVERS = 60.0D;
    public static final double SHARE_OF_A_DASH_COUNTED_AS_REACH = 0.75D;
    public static final double BLOCKS_A_DASH_MAY_PASS_THE_ENEMY_BY = 2.5D;
    public static final double SHORTEST_DASH_THAT_NEEDS_SAFE_GROUND = 0.5D;

    private SpecialMoveRules() {}

    public static boolean isEarned(int hitsLandedSinceTheLast, long ticksSinceTheLast) {
        return hitsLandedSinceTheLast >= LANDED_HITS_THAT_EARN_A_SPECIAL_MOVE && ticksSinceTheLast >= TICKS_BETWEEN_SPECIAL_MOVES;
    }

    public static boolean mayBegin(Timing timing, double reach, Situation situation) {
        boolean withinReach = situation.blocksToTheEnemy() <= reach;
        boolean opensOnAnEnemyStillOnItsWay = situation.enemiesWithinReach() == 0
                && situation.blocksTheEnemyClosesEachTick() >= SLOWEST_APPROACH_THAT_COUNTS_AS_CLOSING;
        switch (timing) {
            case QUICK:
                return withinReach
                        && (situation.enemyIsReeling() || situation.enemiesInsideTheSweep() >= ENEMIES_THAT_MAKE_A_QUICK_MOVE_WORTH_IT);
            case SLOW:
                return opensOnAnEnemyStillOnItsWay
                        && !withinReach
                        && situation.blocksToTheEnemy() <= reach + BLOCKS_AN_ENEMY_COVERS_DURING_A_SLOW_WIND_UP;
            case CHARGED:
                return opensOnAnEnemyStillOnItsWay
                        && situation.blocksToTheEnemy() >= NEAREST_A_CHARGE_BEGINS_FROM
                        && situation.blocksToTheEnemy() <= FURTHEST_A_CHARGE_BEGINS_FROM;
            default:
                return false;
        }
    }

    public static double reachAQuickChargeBeginsWithin(double reachOfTheMove) {
        return reachOfTheMove + BLOCKS_BEYOND_ITS_REACH_A_QUICK_CHARGE_MAY_BEGIN;
    }

    public static boolean mayBeginAQuickCharge(double reach, Situation situation) {
        return mayBegin(Timing.QUICK, reach, situation);
    }

    public static boolean mayTryAgainAfterAnInterruptedCharge(long ticksSinceItWasInterrupted) {
        return ticksSinceItWasInterrupted >= TICKS_BEFORE_ANOTHER_TRY_AFTER_AN_INTERRUPTED_CHARGE;
    }

    public static double furthestItMayBeginFrom(Timing timing, double reach) {
        switch (timing) {
            case SLOW:
                return reach + BLOCKS_AN_ENEMY_COVERS_DURING_A_SLOW_WIND_UP;
            case CHARGED:
                return Math.max(reach, FURTHEST_A_CHARGE_BEGINS_FROM);
            default:
                return reach;
        }
    }

    public static boolean followsWithItsSecondStrike(boolean firstStrikeLandedOnACreatureStillAlive, boolean bodyIsFreeToStrike) {
        return firstStrikeLandedOnACreatureStillAlive && bodyIsFreeToStrike;
    }

    public static int turnAmong(int strikesThatTakeTurns, int specialMovesStruckBefore) {
        return Math.floorMod(specialMovesStruckBefore, strikesThatTakeTurns);
    }

    public static boolean mayGoOnWithItsCombo(boolean specialMoveLetsTheComboGoOn, boolean bodyMayBeginABasicAttack) {
        return specialMoveLetsTheComboGoOn && bodyMayBeginABasicAttack;
    }

    public static ChargeStep nextChargeStep(
            int ticksCharged, int ticksItMustLast, boolean bodyStillCharging, boolean hitSinceTheLastTick, double blocksToTheNearestEnemy, double reachOfTheStrike) {
        if (!bodyStillCharging || hitSinceTheLastTick) {
            return ChargeStep.INTERRUPTED;
        }
        if (blocksToTheNearestEnemy > BLOCKS_BEYOND_WHICH_A_CHARGE_HAS_NO_ENEMY) {
            return ChargeStep.GIVEN_UP;
        }
        if (ticksCharged >= ticksItMustLast && blocksToTheNearestEnemy <= reachOfTheStrike) {
            return ChargeStep.RELEASE;
        }
        return ticksCharged >= LONGEST_A_CHARGE_IS_HELD_TICKS ? ChargeStep.GIVEN_UP : ChargeStep.HOLD;
    }

    public static int ticksAChargeIsWorthHolding(int ticksItMustLast, int powerItsDashMayUse) {
        return Math.max(SHORTEST_CHARGE_TICKS, Math.min(ticksItMustLast, powerItsDashMayUse));
    }

    public static boolean isInsideASweepTowards(double aimX, double aimZ, double otherX, double otherZ) {
        double aimLength = Math.sqrt(aimX * aimX + aimZ * aimZ);
        double otherLength = Math.sqrt(otherX * otherX + otherZ * otherZ);
        if (aimLength < 1.0E-4D || otherLength < 1.0E-4D) {
            return true;
        }
        double cosine = (aimX * otherX + aimZ * otherZ) / (aimLength * otherLength);
        return cosine >= Math.cos(Math.toRadians(DEGREES_EITHER_SIDE_A_SWEEP_COVERS)) - 1.0E-9D;
    }

    public static int powerOf(int ticksCharged) {
        return Math.max(0, Math.min(ticksCharged, FULL_CHARGE_TICKS));
    }

    public static double reachOfAChargedStrike(double reachWithoutTravel, double blocksTheStrikeTravels) {
        return reachWithoutTravel + SHARE_OF_A_DASH_COUNTED_AS_REACH * Math.max(0.0D, blocksTheStrikeTravels);
    }

    public static int powerThatKeepsADashWithin(int ticksCharged, IntToDoubleFunction blocksTravelledAt, double blocksAllowed) {
        int power = powerOf(ticksCharged);
        while (power > 0 && blocksTravelledAt.applyAsDouble(power) > blocksAllowed) {
            power--;
        }
        return power;
    }

    public static double blocksAStretchedDashTravels(double start, double endOfTheStretch, double end, double stretch) {
        return Math.abs(end + endOfTheStretch * (stretch - 1.0D) - start * stretch);
    }

    public static double furthestAStrikeCarriesItsUser(double[] forwardAtEachKeyframe) {
        double furthest = 0.0D;
        for (double forward : forwardAtEachKeyframe) {
            furthest = Math.max(furthest, Math.abs(forward - forwardAtEachKeyframe[0]));
        }
        return furthest;
    }

    public static double slowDownAfter(int ticksCharged) {
        return SLOW_DOWN_AT_FULL_CHARGE * powerOf(ticksCharged) / FULL_CHARGE_TICKS;
    }
}
