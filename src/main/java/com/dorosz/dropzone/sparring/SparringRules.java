package com.dorosz.dropzone.sparring;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class SparringRules {
    private SparringRules() {}

    public static final int BELL_RADIUS = 12;
    public static final int RING_LEASH_MARGIN = 4;
    public static final int MIN_TEAM_SIZE = 1;
    public static final int MAX_TEAM_SIZE = 3;
    public static final int RED = 0;
    public static final int BLUE = 1;
    public static final int TEAM_SIDES = 2;
    public static final int FREE_FOR_ALL = MAX_TEAM_SIZE + 1;
    public static final int MOST_FIGHTERS = TEAM_SIDES * MAX_TEAM_SIZE;
    public static final int FEWEST_FIGHTERS_IN_A_FREE_FOR_ALL = 2;
    public static final int TICKS_BETWEEN_BOUTS_OF_THEIR_OWN = 2 * 24000;

    public static int oneChanceInThisManyChecksOfABoutOfTheirOwn(int ticksBetweenChecks) {
        return Math.max(1, TICKS_BETWEEN_BOUTS_OF_THEIR_OWN / Math.max(1, ticksBetweenChecks));
    }

    public static boolean maySparOnItsOwn(boolean switchedOn, boolean atHome, boolean busy, boolean hurt) {
        return switchedOn && atHome && !busy && !hurt;
    }

    public enum OwnBoutResult {
        STARTED,
        MATCH_RUNNING,
        BOARD_IN_USE,
        TOO_FEW_FREE_PADS,
        DANGER_NEAR,
        TOO_FEW_WILLING_COMPANIONS,
        COULD_NOT_START
    }

    public static final int PAD_REACH_LIMIT_TICKS = 20 * 30;

    public static final int TICKS_ALLOWED_PER_BLOCK_OF_THE_WALK = 10;

    public static boolean gaveUpReachingItsPad(int ticksAwayFromItsPadInTheLobby) {
        return gaveUpReachingItsPad(ticksAwayFromItsPadInTheLobby, 0.0D);
    }

    public static boolean gaveUpReachingItsPad(int ticksAwayFromItsPadInTheLobby, double blocksItHadToWalk) {
        return ticksAwayFromItsPadInTheLobby >= PAD_REACH_LIMIT_TICKS + (long) (Math.max(0.0D, blocksItHadToWalk) * TICKS_ALLOWED_PER_BLOCK_OF_THE_WALK);
    }

    public static boolean livesWithinReachOfTheBell(boolean atHome, boolean hasABed, double blocksFromTheBedToTheBell, int workRadius) {
        return atHome && hasABed && blocksFromTheBedToTheBell <= workRadius;
    }

    public static final int SHORTEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS = 20 * 3;
    public static final int LONGEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS = 20 * 10;
    public static final int SECOND_HOP_FOLLOWS_AFTER_TICKS = 12;
    public static final float CHANCE_OF_A_SECOND_HOP = 0.3F;

    public static int waitUntilTheNextExcitedHop(float roll, float secondHopRoll) {
        if (secondHopRoll < CHANCE_OF_A_SECOND_HOP) {
            return SECOND_HOP_FOLLOWS_AFTER_TICKS;
        }
        float clamped = Math.max(0.0F, Math.min(1.0F, roll));
        return SHORTEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS
                + Math.round(clamped * (LONGEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS - SHORTEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS));
    }

    public static boolean mayBeRung(boolean everySideHasAFighter, boolean aFighterIsStillOnItsWay) {
        return everySideHasAFighter && !aFighterIsStillOnItsWay;
    }
    public static final float YIELD_HEALTH = 1.0F;
    public static final int MATCH_LIMIT_TICKS = 20 * 180;
    public static final int MISSING_FIGHTER_GRACE_TICKS = 100;
    public static final double BOARD_REACH = 8.0D;

    public enum RingResult {
        MATCH_RUNNING,
        NOT_ON_THE_BOARD,
        CANNOT_START,
        STARTS,
        MARKED_READY,
        UNMARKED
    }

    public enum OutcomeKind {
        UNDECIDED,
        WON,
        DRAW,
        CALLED_OFF,
        ABANDONED
    }

    public record Outcome(OutcomeKind kind, int winningSide) {
        public static final int NO_SIDE = -1;
        public static final Outcome UNDECIDED = new Outcome(OutcomeKind.UNDECIDED, NO_SIDE);
        public static final Outcome DRAW = new Outcome(OutcomeKind.DRAW, NO_SIDE);
        public static final Outcome CALLED_OFF = new Outcome(OutcomeKind.CALLED_OFF, NO_SIDE);
        public static final Outcome ABANDONED = new Outcome(OutcomeKind.ABANDONED, NO_SIDE);

        public static Outcome wonBy(int side) {
            return new Outcome(OutcomeKind.WON, side);
        }

        public boolean isDecided() {
            return this.kind != OutcomeKind.UNDECIDED;
        }
    }

    public static int clampTeamSize(int teamSize) {
        return Math.max(MIN_TEAM_SIZE, Math.min(MAX_TEAM_SIZE, teamSize));
    }

    public static boolean isTeamSide(int side) {
        return side >= 0 && side < TEAM_SIDES;
    }

    public static int sideForANewPad(Collection<Integer> sidesOfLinkedPads) {
        int[] counts = new int[TEAM_SIDES];
        for (int side : sidesOfLinkedPads) {
            if (isTeamSide(side)) {
                counts[side]++;
            }
        }
        int fewest = 0;
        for (int side = 1; side < TEAM_SIDES; side++) {
            if (counts[side] < counts[fewest]) {
                fewest = side;
            }
        }
        return fewest;
    }

    public static List<Boolean> openPads(List<Integer> sidesInBoardOrder, int teamSize) {
        int[] taken = new int[TEAM_SIDES];
        List<Boolean> open = new ArrayList<>(sidesInBoardOrder.size());
        for (int side : sidesInBoardOrder) {
            boolean isOpen = isTeamSide(side) && taken[side] < teamSize;
            if (isOpen) {
                taken[side]++;
            }
            open.add(isOpen);
        }
        return open;
    }

    public static boolean closesAnOccupiedPad(List<Integer> sidesInBoardOrder, List<Boolean> occupied, int teamSize) {
        List<Boolean> open = openPads(sidesInBoardOrder, teamSize);
        for (int index = 0; index < open.size(); index++) {
            if (occupied.get(index) && !open.get(index)) {
                return true;
            }
        }
        return false;
    }

    public static boolean everySideHasAFighter(Collection<Integer> sidesOfFighters, int sideCount) {
        Set<Integer> present = new HashSet<>(sidesOfFighters);
        for (int side = 0; side < sideCount; side++) {
            if (!present.contains(side)) {
                return false;
            }
        }
        return true;
    }

    public static RingResult ring(UUID presser, Set<UUID> ownersOnTheBoard, Set<UUID> readyOwners, boolean everySideHasAFighter) {
        if (!ownersOnTheBoard.contains(presser)) {
            return RingResult.NOT_ON_THE_BOARD;
        }
        if (!everySideHasAFighter) {
            return RingResult.CANNOT_START;
        }
        if (ownersOnTheBoard.size() == 1) {
            return RingResult.STARTS;
        }
        if (readyOwners.contains(presser)) {
            return RingResult.UNMARKED;
        }
        Set<UUID> readyWithThePresser = new HashSet<>(readyOwners);
        readyWithThePresser.add(presser);
        return readyWithThePresser.containsAll(ownersOnTheBoard) ? RingResult.STARTS : RingResult.MARKED_READY;
    }

    public enum EntranceCue {
        NONE,
        SALUTE,
        TOLL,
        BEGIN
    }

    public static final int ENTRANCE_GATHER_LIMIT_TICKS = 200;
    public static final int SALUTE_AT_TICK = 10;
    public static final int FIRST_TOLL_AT_TICK = 30;
    public static final int TICKS_BETWEEN_TOLLS = 20;
    public static final int COUNTDOWN_TOLLS = 3;
    public static final int FIGHT_BEGINS_AT_TICK = FIRST_TOLL_AT_TICK + COUNTDOWN_TOLLS * TICKS_BETWEEN_TOLLS;

    public static boolean gatheringIsOver(boolean everyFighterStandsOnItsPad, int ticksSinceTheBellWasRung) {
        return everyFighterStandsOnItsPad || ticksSinceTheBellWasRung >= ENTRANCE_GATHER_LIMIT_TICKS;
    }

    public static EntranceCue entranceCue(int ticksSinceTheFightersGathered) {
        if (ticksSinceTheFightersGathered >= FIGHT_BEGINS_AT_TICK) {
            return EntranceCue.BEGIN;
        }
        if (ticksSinceTheFightersGathered == SALUTE_AT_TICK) {
            return EntranceCue.SALUTE;
        }
        int sinceTheFirstToll = ticksSinceTheFightersGathered - FIRST_TOLL_AT_TICK;
        return sinceTheFirstToll >= 0 && sinceTheFirstToll % TICKS_BETWEEN_TOLLS == 0 ? EntranceCue.TOLL : EntranceCue.NONE;
    }
    public static Outcome outcome(Collection<Integer> sidesOfFightersStillStanding) {
        Set<Integer> standing = new HashSet<>(sidesOfFightersStillStanding);
        if (standing.isEmpty()) {
            return Outcome.DRAW;
        }
        if (standing.size() == 1) {
            return Outcome.wonBy(standing.iterator().next());
        }
        return Outcome.UNDECIDED;
    }

    public static Outcome outcomeAfter(int matchTicks, Collection<Integer> sidesOfFightersStillStanding) {
        Outcome outcome = outcome(sidesOfFightersStillStanding);
        if (!outcome.isDecided() && matchTicks >= MATCH_LIMIT_TICKS) {
            return Outcome.DRAW;
        }
        return outcome;
    }
}
