package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.entity.DodgeStyle;
import com.dorosz.dropzone.entity.GuardStyle;
import java.util.List;

public final class DefenceRules {
    public enum Response {
        NOTHING,
        RAISE_THE_GUARD,
        DODGE
    }

    public enum Side {
        BACK,
        LEFT,
        RIGHT
    }

    public enum Kind {
        STRIKE,
        SHOT,
        BLAST
    }

    public record Blow(int ticksUntilItLands, boolean fromTheFront, Kind kind, float impact) {}

    public record Standing(
            DodgeStyle dodge,
            GuardStyle guard,
            boolean holdsSomethingToGuardWith,
            boolean weaponSuitsTheChosenGuard,
            boolean guardIsWornOut,
            float stamina,
            int blocksInARow,
            boolean guardIsUp,
            long ticksSinceTheLastParry,
            boolean freeForANewMove,
            boolean mayDodgeOutOfWhatHoldsIt,
            float healthADodgeMaySpend,
            boolean aDodgeIsFreeOnce) {}

    public record DodgeBill(float stamina, float health, boolean usesTheFreeDodge) {}

    public static final int NEVER = Integer.MAX_VALUE;
    public static final float STAMINA_A_STEP_COSTS = 3.0F;
    public static final float STAMINA_A_ROLL_COSTS = 4.0F;
    public static final float STAMINA_EACH_BLOCK_IN_A_ROW_ADDS = 0.6F;
    public static final float STAMINA_EACH_IMPACT_GUARD_BLOCK_IN_A_ROW_ADDS = 0.2F;
    public static final float SHARE_OF_ITS_IMPACT_A_PARRY_COSTS = 0.1F;
    public static final float SHARE_OF_THE_PUSH_A_PARRY_LEAVES = 0.4F;
    public static final float SHARE_OF_THE_DAMAGE_AN_IMPACT_GUARD_LETS_THROUGH = 0.2F;
    public static final float IMPACT_OF_A_PLAIN_BLOW = 0.5F;
    public static final float STAMINA_A_BROKEN_GUARD_WAITS_FOR = 7.5F;
    public static final float PUSH_OF_A_BLOCKED_PLAIN_BLOW = 0.25F;
    public static final float SHARE_OF_ITS_IMPACT_ADDED_TO_THE_PUSH = 0.1F;
    public static final float MOST_PUSH_ITS_IMPACT_ADDS = 1.0F;
    public static final long TICKS_WITHOUT_A_BLOCK_THAT_END_A_ROW = 40L;
    public static final int TICKS_AHEAD_A_GUARD_IS_RAISED = 10;
    public static final int TICKS_AHEAD_A_PARRY_IS_TIMED = 5;
    public static final long TICKS_A_TIMED_PARRY_HOLDS = 8L;
    public static final long TICKS_AFTER_A_PARRY_BEFORE_THE_NEXT = 16L;
    public static final int MOST_ENEMIES_NEARBY_IN_A_DUEL = 1;
    public static final double BLOCKS_AROUND_ENEMIES_COUNT_AS_NEARBY = 8.0D;
    public static final int TICKS_AHEAD_A_BLOW_IS_DODGED = 3;
    public static final int TICKS_AHEAD_A_SHOT_IS_DODGED = 4;
    public static final long TICKS_A_GUARD_OUTLASTS_ITS_THREAT = 6L;
    public static final double BLOCKS_A_BLOW_REACHES = 3.0D;
    public static final double BLOCKS_A_SHOT_IS_WATCHED_FROM = 12.0D;
    public static final double BLOCKS_A_SHOT_MAY_PASS_BESIDE_THE_BODY = 0.5D;
    public static final double SLOWEST_FLIGHT_THAT_COUNTS_AS_A_SHOT = 0.5D;
    public static final double BLOCKS_A_SHOT_DROPS_IN_ITS_FIRST_TICK = 0.025D;
    public static final double BLOCKS_A_BLAST_IS_WATCHED_FROM = 7.0D;
    public static final int TICKS_A_CREEPER_SWELLS_BEFORE_IT_BLASTS = 30;
    public static final int TICKS_OF_SWELLING_A_FULL_SWELL_STANDS_FOR = 28;
    public static final float POWER_OF_A_CREEPER_BLAST = 3.0F;
    public static final float POWER_OF_A_CHARGED_CREEPER_BLAST = 6.0F;
    public static final double DAMAGE_A_BLAST_DOES_FOR_EACH_BLOCK_IT_REACHES = 7.0D;

    private DefenceRules() {}

    public static float staminaADodgeCosts(DodgeStyle style) {
        switch (style) {
            case STEP:
                return STAMINA_A_STEP_COSTS;
            case ROLL:
                return STAMINA_A_ROLL_COSTS;
            default:
                return 0.0F;
        }
    }

    public static float staminaABlockCosts(int placeInTheRow, float impact) {
        return staminaABlockCosts(STAMINA_EACH_BLOCK_IN_A_ROW_ADDS, placeInTheRow, impact);
    }

    public static float staminaABlockCosts(float eachBlockInARowAdds, int placeInTheRow, float impact) {
        return eachBlockInARowAdds * placeInTheRow * impact;
    }

    public static float staminaAParryCosts(float impact) {
        return SHARE_OF_ITS_IMPACT_A_PARRY_COSTS * impact;
    }

    public static float staminaEachBlockInARowAdds(boolean takesHeavyBlows) {
        return takesHeavyBlows ? STAMINA_EACH_IMPACT_GUARD_BLOCK_IN_A_ROW_ADDS : STAMINA_EACH_BLOCK_IN_A_ROW_ADDS;
    }

    public static int blocksInARowAfter(int blocksInARow, long ticksSinceTheLastBlock) {
        return ticksSinceTheLastBlock > TICKS_WITHOUT_A_BLOCK_THAT_END_A_ROW ? 0 : blocksInARow;
    }

    public static float pushOfABlockedBlow(boolean carriesAnImpactOfItsOwn, float impact) {
        if (!carriesAnImpactOfItsOwn) {
            return PUSH_OF_A_BLOCKED_PLAIN_BLOW;
        }
        return PUSH_OF_A_BLOCKED_PLAIN_BLOW + Math.min(impact * SHARE_OF_ITS_IMPACT_ADDED_TO_THE_PUSH, MOST_PUSH_ITS_IMPACT_ADDS);
    }

    public static boolean isFromTheFront(double lookX, double lookZ, double towardsItX, double towardsItZ) {
        return lookX * towardsItX + lookZ * towardsItZ > 0.0D;
    }

    public static int ticksUntil(float secondsOfTheMoveLeft, float playSpeed) {
        if (secondsOfTheMoveLeft <= 0.0F) {
            return 0;
        }
        float secondsPlayedEachTick = 0.05F * Math.max(playSpeed, 0.05F);
        return (int) Math.ceil(secondsOfTheMoveLeft / secondsPlayedEachTick - 1.0E-4D);
    }

    public static boolean parriesWithItsWeapon(Standing standing) {
        return standing.guard() == GuardStyle.PARRYING && standing.weaponSuitsTheChosenGuard();
    }

    public static boolean takesHeavyBlows(Standing standing) {
        return standing.guard() == GuardStyle.IMPACT_GUARD && standing.weaponSuitsTheChosenGuard();
    }

    public static boolean guardStops(Kind kind, Standing standing) {
        switch (kind) {
            case SHOT:
                return parriesWithItsWeapon(standing) || takesHeavyBlows(standing);
            case BLAST:
                return takesHeavyBlows(standing);
            default:
                return true;
        }
    }

    public static boolean isParried(long ticksSinceTheParryWasTimed) {
        return ticksSinceTheParryWasTimed < TICKS_A_TIMED_PARRY_HOLDS;
    }

    public static boolean mayParryAgain(long ticksSinceTheLastParry) {
        return ticksSinceTheLastParry > TICKS_AFTER_A_PARRY_BEFORE_THE_NEXT;
    }

    public static boolean timesAParry(Blow blow, Standing standing, long ticksSinceTheLastOneWasTimed) {
        return blow != null
                && parriesWithItsWeapon(standing)
                && blow.kind() != Kind.BLAST
                && blow.fromTheFront()
                && blow.ticksUntilItLands() <= TICKS_AHEAD_A_PARRY_IS_TIMED
                && !isParried(ticksSinceTheLastOneWasTimed)
                && mayParryAgain(standing.ticksSinceTheLastParry());
    }

    public static boolean wouldBeParried(Blow blow, Standing standing) {
        if (!parriesWithItsWeapon(standing) || blow.kind() == Kind.BLAST) {
            return false;
        }
        long ticksBeforeItIsTimed = Math.max(0, blow.ticksUntilItLands() - TICKS_AHEAD_A_PARRY_IS_TIMED);
        return mayParryAgain(standing.ticksSinceTheLastParry() + ticksBeforeItIsTimed);
    }

    public static float staminaTheGuardNeedsFor(Blow blow, Standing standing) {
        if (wouldBeParried(blow, standing)) {
            return 0.0F;
        }
        return staminaABlockCosts(staminaEachBlockInARowAdds(takesHeavyBlows(standing)), standing.blocksInARow() + 1, blow.impact());
    }

    public static boolean guardsAgainst(Blow blow, Standing standing) {
        return standing.guard() != GuardStyle.NONE
                && standing.holdsSomethingToGuardWith()
                && !standing.guardIsWornOut()
                && blow.fromTheFront()
                && guardStops(blow.kind(), standing)
                && standing.stamina() >= staminaTheGuardNeedsFor(blow, standing);
    }

    public static boolean isADuel(int enemiesNearby) {
        return enemiesNearby <= MOST_ENEMIES_NEARBY_IN_A_DUEL;
    }

    public static boolean lowersTheGuardAfterAParry(int enemiesNearby) {
        return isADuel(enemiesNearby);
    }

    public static boolean holdsTheNextSwingBackForAParry(Blow blow, Standing standing, int enemiesNearby) {
        return blow != null
                && isADuel(enemiesNearby)
                && blow.ticksUntilItLands() <= TICKS_AHEAD_A_GUARD_IS_RAISED
                && wouldBeParried(blow, standing)
                && guardsAgainst(blow, standing);
    }

    public static boolean staysWornOut(boolean guardIsWornOut, float stamina) {
        return guardIsWornOut && stamina < STAMINA_A_BROKEN_GUARD_WAITS_FOR;
    }

    public static boolean canPayForADodge(Standing standing) {
        if (standing.dodge() == DodgeStyle.NONE) {
            return false;
        }
        return standing.aDodgeIsFreeOnce() || standing.stamina() + standing.healthADodgeMaySpend() >= staminaADodgeCosts(standing.dodge());
    }

    public static DodgeBill billForADodge(DodgeStyle style, float stamina, boolean aDodgeIsFreeOnce, boolean staggered) {
        float cost = staminaADodgeCosts(style);
        float held = Math.max(0.0F, stamina);
        if (held >= cost) {
            return new DodgeBill(cost, 0.0F, staggered && aDodgeIsFreeOnce);
        }
        if (aDodgeIsFreeOnce) {
            return new DodgeBill(0.0F, 0.0F, true);
        }
        return new DodgeBill(held, cost - held, false);
    }

    public static Response responseTo(Blow blow, Standing standing) {
        if (blow == null) {
            return Response.NOTHING;
        }
        if (standing.freeForANewMove() && guardsAgainst(blow, standing)) {
            return blow.ticksUntilItLands() <= TICKS_AHEAD_A_GUARD_IS_RAISED ? Response.RAISE_THE_GUARD : Response.NOTHING;
        }
        if (blow.kind() == Kind.BLAST || !(standing.freeForANewMove() || standing.mayDodgeOutOfWhatHoldsIt())) {
            return Response.NOTHING;
        }
        int ticksAheadItIsDodged = blow.kind() == Kind.SHOT ? TICKS_AHEAD_A_SHOT_IS_DODGED : TICKS_AHEAD_A_BLOW_IS_DODGED;
        return canPayForADodge(standing) && blow.ticksUntilItLands() <= ticksAheadItIsDodged ? Response.DODGE : Response.NOTHING;
    }

    public static boolean keepsTheGuardUp(Blow blow, Standing standing, long ticksSinceTheLastBlowItGuarded) {
        if (blow != null && guardsAgainst(blow, standing)) {
            return true;
        }
        if (blow != null && blow.kind() == Kind.STRIKE && blow.fromTheFront()) {
            return false;
        }
        float nextPlainBlock = staminaABlockCosts(
                staminaEachBlockInARowAdds(takesHeavyBlows(standing)), standing.blocksInARow() + 1, IMPACT_OF_A_PLAIN_BLOW);
        return ticksSinceTheLastBlowItGuarded <= TICKS_A_GUARD_OUTLASTS_ITS_THREAT && standing.stamina() >= nextPlainBlock;
    }

    public static List<Side> sidesToTry(boolean awayFromAShot, boolean leftBeforeRight) {
        Side first = leftBeforeRight ? Side.LEFT : Side.RIGHT;
        Side second = leftBeforeRight ? Side.RIGHT : Side.LEFT;
        return awayFromAShot ? List.of(first, second, Side.BACK) : List.of(Side.BACK, first, second);
    }

    public static int ticksUntilACreeperBlasts(float shareOfAFullSwell) {
        int ticksSwollen = Math.round(Math.max(0.0F, shareOfAFullSwell) * TICKS_OF_SWELLING_A_FULL_SWELL_STANDS_FOR);
        return Math.max(0, TICKS_A_CREEPER_SWELLS_BEFORE_IT_BLASTS - ticksSwollen);
    }

    public static float damageOfABlastAt(double blocksAway, float power) {
        double reach = 2.0D * power;
        if (reach <= 0.0D || blocksAway >= reach) {
            return 0.0F;
        }
        double exposure = 1.0D - Math.max(0.0D, blocksAway) / reach;
        return (float) ((exposure * exposure + exposure) / 2.0D * DAMAGE_A_BLAST_DOES_FOR_EACH_BLOCK_IT_REACHES * reach + 1.0D);
    }

    public static int ticksUntilAShotArrives(
            double toTheFeetX,
            double toTheFeetY,
            double toTheFeetZ,
            double flightX,
            double flightY,
            double flightZ,
            double halfWidthOfTheBody,
            double heightOfTheBody) {
        double levelSpeedSquared = flightX * flightX + flightZ * flightZ;
        if (levelSpeedSquared < SLOWEST_FLIGHT_THAT_COUNTS_AS_A_SHOT * SLOWEST_FLIGHT_THAT_COUNTS_AS_A_SHOT) {
            return NEVER;
        }
        double ticksUntilItIsNearest = (toTheFeetX * flightX + toTheFeetZ * flightZ) / levelSpeedSquared;
        if (ticksUntilItIsNearest < 0.0D) {
            return NEVER;
        }
        double missesByX = toTheFeetX - flightX * ticksUntilItIsNearest;
        double missesByZ = toTheFeetZ - flightZ * ticksUntilItIsNearest;
        if (Math.sqrt(missesByX * missesByX + missesByZ * missesByZ) > halfWidthOfTheBody + BLOCKS_A_SHOT_MAY_PASS_BESIDE_THE_BODY) {
            return NEVER;
        }
        double heightAboveTheFeet = flightY * ticksUntilItIsNearest
                - BLOCKS_A_SHOT_DROPS_IN_ITS_FIRST_TICK * ticksUntilItIsNearest * ticksUntilItIsNearest
                - toTheFeetY;
        if (heightAboveTheFeet < -BLOCKS_A_SHOT_MAY_PASS_BESIDE_THE_BODY
                || heightAboveTheFeet > heightOfTheBody + BLOCKS_A_SHOT_MAY_PASS_BESIDE_THE_BODY) {
            return NEVER;
        }
        return (int) Math.ceil(ticksUntilItIsNearest);
    }
}
