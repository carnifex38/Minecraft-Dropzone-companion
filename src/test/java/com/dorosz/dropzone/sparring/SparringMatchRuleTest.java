package com.dorosz.dropzone.sparring;

import java.util.List;

import com.dorosz.dropzone.sparring.SparringRules.Outcome;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringMatchRuleTest {
    private static final List<Integer> BOTH = List.of(SparringRules.RED, SparringRules.BLUE);

    @Test
    void theRuleCyclesFromKnockoutThroughEveryPointsLengthAndBack() {
        SparringMatchRule rule = SparringMatchRule.KNOCKOUT;
        assertFalse(rule.countsPoints());
        for (int minutes : SparringMatchRule.POINTS_MATCH_LENGTHS_IN_MINUTES) {
            rule = rule.next();
            assertTrue(rule.countsPoints());
            assertEquals(minutes * 1200, rule.lengthInTicks());
            assertEquals(rule, SparringMatchRule.decoded(rule.encoded()));
        }
        assertEquals(SparringMatchRule.KNOCKOUT, rule.next());
        assertEquals(SparringMatchRule.KNOCKOUT, SparringMatchRule.decoded(4));
        assertFalse(SparringMatchRule.isAllowed(-1));
    }

    @Test
    void aPointsMatchRunsToItsTimeAndTheSideWithMorePointsWins() {
        SparringMatchRule oneMinute = new SparringMatchRule(1);
        int end = oneMinute.lengthInTicks();
        assertEquals(Outcome.UNDECIDED, oneMinute.outcomeAfter(end - 1, BOTH, 5, 0));
        assertEquals(Outcome.wonBy(SparringRules.RED), oneMinute.outcomeAfter(end, BOTH, 3, 2));
        assertEquals(Outcome.wonBy(SparringRules.BLUE), oneMinute.outcomeAfter(end, BOTH, 0, 1));
        assertEquals(Outcome.DRAW, oneMinute.outcomeAfter(end, BOTH, 2, 2));
    }

    @Test
    void aPointsMatchEndsEarlyOnlyWhenASideHasNobodyLeftInIt() {
        SparringMatchRule oneMinute = new SparringMatchRule(1);
        assertEquals(Outcome.wonBy(SparringRules.BLUE), oneMinute.outcomeAfter(10, List.of(SparringRules.BLUE), 4, 0));
        assertEquals(Outcome.DRAW, oneMinute.outcomeAfter(10, List.of(), 1, 0));
    }

    @Test
    void aFreeForAllOnPointsGoesToTheOneFighterStillInItWithTheMostPoints() {
        SparringMatchRule oneMinute = new SparringMatchRule(1);
        int end = oneMinute.lengthInTicks();
        assertEquals(Outcome.wonBy(2), oneMinute.outcomeAfter(end, List.of(0, 1, 2), new int[] {1, 0, 3}));
        assertEquals(Outcome.DRAW, oneMinute.outcomeAfter(end, List.of(0, 1, 2), new int[] {2, 0, 2}));
        assertEquals(Outcome.wonBy(1), oneMinute.outcomeAfter(end, List.of(0, 1), new int[] {1, 2, 9}));
        assertEquals(Outcome.UNDECIDED, oneMinute.outcomeAfter(end - 1, List.of(0, 1, 2), new int[] {1, 0, 3}));
        assertEquals(Outcome.wonBy(3), SparringMatchRule.KNOCKOUT.outcomeAfter(10, List.of(3), new int[6]));
    }

    @Test
    void aKnockoutMatchIgnoresPoints() {
        assertEquals(Outcome.UNDECIDED, SparringMatchRule.KNOCKOUT.outcomeAfter(10, BOTH, 9, 0));
        assertEquals(Outcome.wonBy(SparringRules.RED), SparringMatchRule.KNOCKOUT.outcomeAfter(10, List.of(SparringRules.RED), 0, 9));
        assertEquals(Outcome.DRAW, SparringMatchRule.KNOCKOUT.outcomeAfter(SparringRules.MATCH_LIMIT_TICKS, BOTH, 9, 0));
    }
}
