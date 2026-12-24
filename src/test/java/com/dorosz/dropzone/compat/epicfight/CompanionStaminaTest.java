package com.dorosz.dropzone.compat.epicfight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CompanionStaminaTest {
    private static final float TOLERANCE = 1.0E-4F;
    private static final boolean FREE = false;
    private static final boolean HELD_BY_A_MOVE = true;

    private static float refilledInOneTickAt(float points) {
        return CompanionStamina.refilledInOneTick(points, CompanionStamina.MOST, CompanionStamina.PLAIN_REFILL_RATE);
    }

    @Test
    void aCompanionStartsWithFifteenPoints() {
        assertEquals(15.0F, new CompanionStamina().points(), TOLERANCE);
    }

    @Test
    void payingTakesTheCostAwayWhenThePoolCoversIt() {
        CompanionStamina stamina = new CompanionStamina();

        assertTrue(stamina.pay(4.0F));

        assertEquals(11.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void aCostThePoolCannotCoverIsNotPaidAndTakesNothing() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.setPoints(2.0F);

        assertFalse(stamina.pay(3.0F));

        assertEquals(2.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void nothingRefillsForThirtyTicksAfterPaying() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.pay(3.0F);

        for (int tick = 0; tick < CompanionStamina.TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS - 1; tick++) {
            stamina.tick(FREE);
        }

        assertEquals(12.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void theRefillBeginsOnTheThirtiethTickAfterPaying() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.pay(3.0F);

        for (int tick = 0; tick < CompanionStamina.TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS; tick++) {
            stamina.tick(FREE);
        }

        assertEquals(12.0F + refilledInOneTickAt(12.0F), stamina.points(), TOLERANCE);
    }

    @Test
    void theWaitBeforeTheRefillDoesNotRunDownWhileAMoveHoldsTheCompanion() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.pay(3.0F);

        for (int tick = 0; tick < 200; tick++) {
            stamina.tick(HELD_BY_A_MOVE);
        }

        assertEquals(12.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void holdingTheRefillBackStartsTheWaitAgain() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.pay(3.0F);
        for (int tick = 0; tick < CompanionStamina.TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS - 1; tick++) {
            stamina.tick(FREE);
        }

        stamina.holdTheRefillBack();
        stamina.tick(FREE);

        assertEquals(12.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void anEmptyPoolRefillsFifteenHundredthsOfAPointInItsFirstTick() {
        assertEquals(0.15F, refilledInOneTickAt(0.0F), TOLERANCE);
    }

    @Test
    void theRefillQuickensAsThePoolFills() {
        assertTrue(refilledInOneTickAt(10.0F) > refilledInOneTickAt(5.0F));
        assertTrue(refilledInOneTickAt(5.0F) > refilledInOneTickAt(0.0F));
    }

    @Test
    void anEmptyPoolIsFullAgainWithinFourSecondsOfTheRefillBeginning() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.setPoints(0.0F);
        int ticks = 0;

        while (stamina.points() < CompanionStamina.MOST && ticks < 1000) {
            stamina.tick(FREE);
            ticks++;
        }

        assertEquals(CompanionStamina.MOST, stamina.points(), TOLERANCE);
        assertTrue(ticks <= 80, "ticks until full: " + ticks);
    }

    @Test
    void thePoolNeverHoldsMoreThanFifteenOrLessThanNothing() {
        CompanionStamina stamina = new CompanionStamina();

        stamina.setPoints(99.0F);
        assertEquals(15.0F, stamina.points(), TOLERANCE);

        stamina.setPoints(-3.0F);
        assertEquals(0.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void aLargerPoolHoldsMoreAndASmallerOneLosesWhatNoLongerFits() {
        CompanionStamina stamina = new CompanionStamina();

        stamina.setLimits(21.0F, CompanionStamina.PLAIN_REFILL_RATE);
        assertEquals(21.0F, stamina.most(), TOLERANCE);
        assertEquals(15.0F, stamina.points(), TOLERANCE);
        stamina.setPoints(99.0F);
        assertEquals(21.0F, stamina.points(), TOLERANCE);

        stamina.setLimits(CompanionStamina.MOST, CompanionStamina.PLAIN_REFILL_RATE);
        assertEquals(15.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void givingAddsPointsUpToTheMost() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.setPoints(10.0F);

        stamina.give(2.0F);
        assertEquals(12.0F, stamina.points(), TOLERANCE);

        stamina.give(50.0F);
        assertEquals(15.0F, stamina.points(), TOLERANCE);
    }

    @Test
    void aFasterRefillRateRefillsMoreEachTickAndSkipsTheEndOfTheWait() {
        assertEquals(0, CompanionStamina.ticksOfTheWaitSkippedAt(1.0F));
        assertEquals(4, CompanionStamina.ticksOfTheWaitSkippedAt(1.15F));
        assertEquals(5, CompanionStamina.ticksOfTheWaitSkippedAt(1.2F));
        assertEquals(7, CompanionStamina.ticksOfTheWaitSkippedAt(1.3F));
        assertEquals(9, CompanionStamina.ticksOfTheWaitSkippedAt(1.4F));
        assertEquals(
                refilledInOneTickAt(6.0F) * 1.4F,
                CompanionStamina.refilledInOneTick(6.0F, CompanionStamina.MOST, 1.4F),
                TOLERANCE);
    }

    @Test
    void aPoolWithAFasterRefillRateBeginsToRefillThatManyTicksSooner() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.setLimits(CompanionStamina.MOST, 1.4F);
        stamina.pay(3.0F);

        for (int tick = 0; tick < CompanionStamina.TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS - 10; tick++) {
            stamina.tick(FREE);
        }
        assertEquals(12.0F, stamina.points(), TOLERANCE);

        stamina.tick(FREE);
        assertEquals(12.0F + CompanionStamina.refilledInOneTick(12.0F, CompanionStamina.MOST, 1.4F), stamina.points(), TOLERANCE);
    }

    @Test
    void lettingItRefillNowEndsTheWait() {
        CompanionStamina stamina = new CompanionStamina();
        stamina.pay(3.0F);
        assertTrue(stamina.isWaitingToRefill());

        stamina.letItRefillNow();
        stamina.tick(FREE);

        assertFalse(stamina.isWaitingToRefill());
        assertEquals(12.0F + refilledInOneTickAt(12.0F), stamina.points(), TOLERANCE);
    }
}
