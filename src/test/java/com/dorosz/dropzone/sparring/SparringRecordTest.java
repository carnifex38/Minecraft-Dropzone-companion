package com.dorosz.dropzone.sparring;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringRecordTest {
    @Test
    void winsBuildAStreakThatALossEndsAndADrawLeavesAlone() {
        SparringRecord record = SparringRecord.EMPTY.afterAWin().afterAWin().afterADraw().afterAWin();
        assertEquals(new SparringRecord(3, 0, 1, 3, 3), record);
        SparringRecord beaten = record.afterALoss();
        assertEquals(new SparringRecord(3, 1, 1, 0, 3), beaten);
        assertEquals(new SparringRecord(4, 1, 1, 1, 3), beaten.afterAWin());
        assertEquals(5, beaten.matches());
    }

    @Test
    void aRecordSurvivesBeingWrittenAsText() {
        SparringRecord record = new SparringRecord(7, 2, 1, 4, 5);
        assertEquals(record, SparringRecord.decoded(record.encoded()));
        assertEquals("", SparringRecord.EMPTY.encoded());
        assertTrue(SparringRecord.decoded("").isEmpty());
        assertTrue(SparringRecord.decoded("1,2,three,4,5").isEmpty());
        assertTrue(SparringRecord.decoded("1,2,3").isEmpty());
    }

    @Test
    void aRecordThatCannotBeTrueIsCorrected() {
        assertEquals(new SparringRecord(2, 0, 0, 2, 2), new SparringRecord(2, -3, 0, 9, 1));
    }

    @Test
    void theChampionIsWhoeverFirstHoldsTheMostWinsAtTheBell() {
        SparringChampions champions = new SparringChampions();
        UUID luna = UUID.randomUUID();
        UUID mira = UUID.randomUUID();
        assertTrue(champions.champion().isEmpty());
        assertTrue(champions.recordAWin(luna, "Luna"));
        assertFalse(champions.recordAWin(mira, "Mira"), "an equal tally does not take the title");
        assertEquals(luna, champions.champion().orElseThrow().companionId());
        assertTrue(champions.recordAWin(mira, "Mira"));
        assertFalse(champions.recordAWin(mira, "Mira the Second"), "the champion winning again is not a new champion");
        assertEquals(new SparringChampions.Tally(mira, "Mira the Second", 3), champions.champion().orElseThrow());
    }

    @Test
    void savedTalliesComeBackWithTheirChampionAndTheListStaysShort() {
        SparringChampions champions = new SparringChampions();
        UUID luna = UUID.randomUUID();
        champions.recordAWin(luna, "Luna");
        champions.recordAWin(luna, "Luna");
        for (int other = 0; other < SparringChampions.MOST_FIGHTERS_REMEMBERED + 5; other++) {
            champions.recordAWin(UUID.randomUUID(), "Other " + other);
        }
        assertEquals(SparringChampions.MOST_FIGHTERS_REMEMBERED, champions.tallies().size());
        SparringChampions loaded = new SparringChampions();
        loaded.restore(champions.tallies(), luna);
        assertEquals(new SparringChampions.Tally(luna, "Luna", 2), loaded.champion().orElseThrow());
        loaded.restore(champions.tallies(), UUID.randomUUID());
        assertTrue(loaded.champion().isEmpty(), "a champion nobody has a tally for is dropped");
    }
}
