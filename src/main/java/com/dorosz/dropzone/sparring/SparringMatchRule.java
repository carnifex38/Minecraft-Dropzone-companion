package com.dorosz.dropzone.sparring;

import java.util.List;

public record SparringMatchRule(int pointsMatchMinutes) {
    public static final SparringMatchRule KNOCKOUT = new SparringMatchRule(0);
    public static final List<Integer> POINTS_MATCH_LENGTHS_IN_MINUTES = List.of(1, 2, 3, 5);
    public static final int GETS_BACK_UP_AFTER_TICKS = 60;
    private static final int TICKS_A_MINUTE = 20 * 60;

    public static boolean isAllowed(int encoded) {
        return encoded == 0 || POINTS_MATCH_LENGTHS_IN_MINUTES.contains(encoded);
    }

    public static SparringMatchRule decoded(int encoded) {
        return isAllowed(encoded) ? new SparringMatchRule(encoded) : KNOCKOUT;
    }

    public int encoded() {
        return this.pointsMatchMinutes;
    }

    public boolean countsPoints() {
        return this.pointsMatchMinutes > 0;
    }

    public int lengthInTicks() {
        return this.countsPoints() ? this.pointsMatchMinutes * TICKS_A_MINUTE : SparringRules.MATCH_LIMIT_TICKS;
    }

    public SparringMatchRule next() {
        int index = POINTS_MATCH_LENGTHS_IN_MINUTES.indexOf(this.pointsMatchMinutes) + 1;
        return index >= POINTS_MATCH_LENGTHS_IN_MINUTES.size() ? KNOCKOUT : new SparringMatchRule(POINTS_MATCH_LENGTHS_IN_MINUTES.get(index));
    }

    public SparringRules.Outcome outcomeAfter(int matchTicks, java.util.Collection<Integer> sidesOfFightersStillInTheMatch, int redPoints, int bluePoints) {
        if (!this.countsPoints()) {
            return SparringRules.outcomeAfter(matchTicks, sidesOfFightersStillInTheMatch);
        }
        SparringRules.Outcome byPresence = SparringRules.outcome(sidesOfFightersStillInTheMatch);
        if (byPresence.isDecided() || matchTicks < this.lengthInTicks()) {
            return byPresence;
        }
        if (redPoints == bluePoints) {
            return SparringRules.Outcome.DRAW;
        }
        return SparringRules.Outcome.wonBy(redPoints > bluePoints ? SparringRules.RED : SparringRules.BLUE);
    }
}
