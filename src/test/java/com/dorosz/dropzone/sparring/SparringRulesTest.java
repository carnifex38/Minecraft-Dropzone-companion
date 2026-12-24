package com.dorosz.dropzone.sparring;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.sparring.SparringRules.Outcome;
import com.dorosz.dropzone.sparring.SparringRules.OutcomeKind;
import com.dorosz.dropzone.sparring.SparringRules.RingResult;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringRulesTest {
    private static final int RED = SparringRules.RED;
    private static final int BLUE = SparringRules.BLUE;
    private static final UUID ANNA = new UUID(0L, 1L);
    private static final UUID BORIS = new UUID(0L, 2L);
    private static final UUID CLARA = new UUID(0L, 3L);

    @Test
    void aNewPadJoinsTheSideWithFewerPadsAndRedOnATie() {
        assertEquals(RED, SparringRules.sideForANewPad(List.of()));
        assertEquals(BLUE, SparringRules.sideForANewPad(List.of(RED)));
        assertEquals(RED, SparringRules.sideForANewPad(List.of(RED, BLUE)));
        assertEquals(RED, SparringRules.sideForANewPad(List.of(BLUE, BLUE, RED)));
    }

    @Test
    void theFirstPadsOfEachSideAreOpenUpToTheTeamSize() {
        List<Integer> sides = List.of(RED, RED, BLUE, RED, BLUE, BLUE);
        assertEquals(List.of(true, false, true, false, false, false), SparringRules.openPads(sides, 1));
        assertEquals(List.of(true, true, true, false, true, false), SparringRules.openPads(sides, 2));
        assertEquals(List.of(true, true, true, true, true, true), SparringRules.openPads(sides, 3));
    }

    @Test
    void aSmallerTeamSizeOrAMovedPadMayNotCloseAnOccupiedPad() {
        List<Integer> sides = List.of(RED, RED, BLUE, BLUE);
        assertTrue(SparringRules.closesAnOccupiedPad(sides, List.of(false, true, false, false), 1));
        assertFalse(SparringRules.closesAnOccupiedPad(sides, List.of(true, false, true, false), 1));
        assertFalse(SparringRules.closesAnOccupiedPad(sides, List.of(true, true, true, true), 2));
        assertTrue(SparringRules.closesAnOccupiedPad(List.of(BLUE, RED, BLUE, BLUE), List.of(false, false, false, true), 2));
    }

    @Test
    void theTeamSizeStaysBetweenOneAndThree() {
        assertEquals(1, SparringRules.clampTeamSize(0));
        assertEquals(2, SparringRules.clampTeamSize(2));
        assertEquals(3, SparringRules.clampTeamSize(9));
    }

    @Test
    void aMatchNeedsAFighterOnEverySide() {
        assertFalse(SparringRules.everySideHasAFighter(List.of(), SparringRules.TEAM_SIDES));
        assertFalse(SparringRules.everySideHasAFighter(List.of(RED, RED), SparringRules.TEAM_SIDES));
        assertTrue(SparringRules.everySideHasAFighter(List.of(RED, BLUE, BLUE), SparringRules.TEAM_SIDES));
        assertTrue(SparringRules.everySideHasAFighter(List.of(0, 1, 2), 3));
        assertFalse(SparringRules.everySideHasAFighter(List.of(0, 2), 3));
    }

    @Test
    void theOnlyOwnerOnTheBoardRingsTheBellAtOnce() {
        assertEquals(RingResult.STARTS, SparringRules.ring(ANNA, Set.of(ANNA), Set.of(), true));
    }

    @Test
    void nobodyStartsAMatchWithAnEmptySideOrWithoutAFighterOfTheirOwn() {
        assertEquals(RingResult.CANNOT_START, SparringRules.ring(ANNA, Set.of(ANNA), Set.of(), false));
        assertEquals(RingResult.NOT_ON_THE_BOARD, SparringRules.ring(CLARA, Set.of(ANNA, BORIS), Set.of(ANNA, BORIS), true));
    }

    @Test
    void severalOwnersEachMarkReadyAndTheLastOneStartsTheMatch() {
        Set<UUID> owners = Set.of(ANNA, BORIS, CLARA);
        assertEquals(RingResult.MARKED_READY, SparringRules.ring(ANNA, owners, Set.of(), true));
        assertEquals(RingResult.MARKED_READY, SparringRules.ring(BORIS, owners, Set.of(ANNA), true));
        assertEquals(RingResult.STARTS, SparringRules.ring(CLARA, owners, Set.of(ANNA, BORIS), true));
    }

    @Test
    void aReadyOwnerWhoPressesAgainIsNoLongerReady() {
        assertEquals(RingResult.UNMARKED, SparringRules.ring(ANNA, Set.of(ANNA, BORIS), Set.of(ANNA), true));
    }

    @Test
    void theLastSideStandingWinsAndNobodyStandingIsADraw() {
        assertEquals(OutcomeKind.UNDECIDED, SparringRules.outcome(List.of(RED, BLUE)).kind());
        assertEquals(OutcomeKind.UNDECIDED, SparringRules.outcome(List.of(RED, RED, BLUE)).kind());
        assertEquals(Outcome.wonBy(BLUE), SparringRules.outcome(List.of(BLUE, BLUE)));
        assertEquals(Outcome.wonBy(RED), SparringRules.outcome(List.of(RED)));
        assertEquals(Outcome.DRAW, SparringRules.outcome(List.of()));
    }

    @Test
    void everyPadItsOwnSideIsDecidedTheSameWay() {
        assertEquals(OutcomeKind.UNDECIDED, SparringRules.outcome(List.of(0, 3, 5)).kind());
        assertEquals(Outcome.wonBy(3), SparringRules.outcome(List.of(3)));
    }

    @Test
    void anUndecidedMatchEndsInADrawAtTheTimeLimit() {
        assertEquals(OutcomeKind.UNDECIDED, SparringRules.outcomeAfter(SparringRules.MATCH_LIMIT_TICKS - 1, List.of(RED, BLUE)).kind());
        assertEquals(Outcome.DRAW, SparringRules.outcomeAfter(SparringRules.MATCH_LIMIT_TICKS, List.of(RED, BLUE)));
        assertEquals(Outcome.wonBy(RED), SparringRules.outcomeAfter(SparringRules.MATCH_LIMIT_TICKS, List.of(RED)));
    }

    @Test
    void theEntranceSalutesOnceTollsThreeTimesAndThenBegins() {
        int salutes = 0;
        int tolls = 0;
        int lastTollTick = -1;
        for (int tick = 0; tick < SparringRules.FIGHT_BEGINS_AT_TICK; tick++) {
            switch (SparringRules.entranceCue(tick)) {
                case SALUTE -> {
                    salutes++;
                    assertEquals(0, tolls, "the salute comes before the first toll");
                }
                case TOLL -> {
                    if (lastTollTick >= 0) {
                        assertEquals(SparringRules.TICKS_BETWEEN_TOLLS, tick - lastTollTick);
                    }
                    lastTollTick = tick;
                    tolls++;
                }
                case BEGIN -> throw new AssertionError("the fight begins too early, at tick " + tick);
                default -> { }
            }
        }
        assertEquals(1, salutes);
        assertEquals(3, tolls);
        assertEquals(SparringRules.TICKS_BETWEEN_TOLLS, SparringRules.FIGHT_BEGINS_AT_TICK - lastTollTick);
        assertEquals(SparringRules.EntranceCue.BEGIN, SparringRules.entranceCue(SparringRules.FIGHT_BEGINS_AT_TICK));
        assertEquals(SparringRules.EntranceCue.BEGIN, SparringRules.entranceCue(SparringRules.FIGHT_BEGINS_AT_TICK + 50));
    }

    @Test
    void theCountdownWaitsForEveryFighterButNotForever() {
        assertTrue(SparringRules.gatheringIsOver(true, 1));
        assertFalse(SparringRules.gatheringIsOver(false, SparringRules.ENTRANCE_GATHER_LIMIT_TICKS - 1));
        assertTrue(SparringRules.gatheringIsOver(false, SparringRules.ENTRANCE_GATHER_LIMIT_TICKS));
    }

    @Test
    void aCompanionSparsOnItsOwnOnlyWhenSwitchedOnAtHomeIdleAndUnhurt() {
        assertTrue(SparringRules.maySparOnItsOwn(true, true, false, false));
        assertFalse(SparringRules.maySparOnItsOwn(false, true, false, false));
        assertFalse(SparringRules.maySparOnItsOwn(true, false, false, false));
        assertFalse(SparringRules.maySparOnItsOwn(true, true, true, false));
        assertFalse(SparringRules.maySparOnItsOwn(true, true, false, true));
    }

    @Test
    void aBellChecksOftenEnoughForABoutAboutEveryTwoDays() {
        assertEquals(4800, com.dorosz.dropzone.config.ServerRules.oneChanceInThisManyChecksOfABoutOfTheirOwn(2, 10));
        assertEquals(1, com.dorosz.dropzone.config.ServerRules.oneChanceInThisManyChecksOfABoutOfTheirOwn(2, 100000));
        assertEquals(48000, com.dorosz.dropzone.config.ServerRules.oneChanceInThisManyChecksOfABoutOfTheirOwn(2, 0));
    }

    @Test
    void aFighterGivesUpOnAPadItCannotReachAfterHalfAMinuteInTheLobby() {
        assertFalse(SparringRules.gaveUpReachingItsPad(0));
        assertFalse(SparringRules.gaveUpReachingItsPad(SparringRules.PAD_REACH_LIMIT_TICKS - 1));
        assertTrue(SparringRules.gaveUpReachingItsPad(SparringRules.PAD_REACH_LIMIT_TICKS));
        assertEquals(600, SparringRules.PAD_REACH_LIMIT_TICKS);
    }

    @Test
    void aHomeCompanionBelongsToABellItsWorkRadiusReachesFromItsBed() {
        assertTrue(SparringRules.livesWithinReachOfTheBell(true, true, 32.0D, 32));
        assertFalse(SparringRules.livesWithinReachOfTheBell(true, true, 32.1D, 32));
        assertFalse(SparringRules.livesWithinReachOfTheBell(false, true, 5.0D, 32));
        assertFalse(SparringRules.livesWithinReachOfTheBell(true, false, 5.0D, 32));
    }

    @Test
    void aFighterCalledFromFarAwayGetsLongerToReachItsPad() {
        int limit = SparringRules.PAD_REACH_LIMIT_TICKS;
        assertTrue(SparringRules.gaveUpReachingItsPad(limit, 0.0D));
        assertFalse(SparringRules.gaveUpReachingItsPad(limit, 40.0D));
        assertFalse(SparringRules.gaveUpReachingItsPad(limit + 40 * SparringRules.TICKS_ALLOWED_PER_BLOCK_OF_THE_WALK - 1, 40.0D));
        assertTrue(SparringRules.gaveUpReachingItsPad(limit + 40 * SparringRules.TICKS_ALLOWED_PER_BLOCK_OF_THE_WALK, 40.0D));
    }

    @Test
    void theBellWaitsForAFighterThatIsStillOnItsWay() {
        assertTrue(SparringRules.mayBeRung(true, false));
        assertFalse(SparringRules.mayBeRung(true, true));
        assertFalse(SparringRules.mayBeRung(false, false));
    }

    @Test
    void aSpectatorHopsEveryFewSecondsAndSometimesTwiceInARow() {
        assertEquals(SparringRules.SHORTEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS, SparringRules.waitUntilTheNextExcitedHop(0.0F, 1.0F));
        assertEquals(SparringRules.LONGEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS, SparringRules.waitUntilTheNextExcitedHop(1.0F, 1.0F));
        assertEquals(SparringRules.SECOND_HOP_FOLLOWS_AFTER_TICKS, SparringRules.waitUntilTheNextExcitedHop(1.0F, 0.0F));
        assertEquals(SparringRules.SHORTEST_WAIT_BETWEEN_EXCITED_HOPS_TICKS, SparringRules.waitUntilTheNextExcitedHop(0.5F, SparringRules.CHANCE_OF_A_SECOND_HOP) - 70);
    }
}
