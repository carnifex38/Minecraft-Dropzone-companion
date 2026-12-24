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
        CALLED_OFF
    }

    public record Outcome(OutcomeKind kind, int winningSide) {
        public static final int NO_SIDE = -1;
        public static final Outcome UNDECIDED = new Outcome(OutcomeKind.UNDECIDED, NO_SIDE);
        public static final Outcome DRAW = new Outcome(OutcomeKind.DRAW, NO_SIDE);
        public static final Outcome CALLED_OFF = new Outcome(OutcomeKind.CALLED_OFF, NO_SIDE);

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

    @FunctionalInterface
    public interface WinRule {
        Outcome outcomeAfter(int matchTicks, Collection<Integer> sidesOfFightersStillStanding);
    }

    public static final int ENTRANCE_TICKS = 0;
    public static final WinRule LAST_SIDE_STANDING = SparringRules::outcomeAfter;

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
