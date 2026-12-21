package com.dorosz.dropzone.ai.mining;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DigTimingTest {
    @Test
    void stoneWithAnIronPickaxeTakesTheVanillaEightTicks() {
        assertEquals(8, DigTiming.ticksToBreak(1.5F, 6.0F, true), "stone hardness 1.5 at iron speed 6 should be 7.5 ticks rounded up");
    }

    @Test
    void aSlowerToolTakesLongerOnTheSameBlock() {
        int iron = DigTiming.ticksToBreak(1.5F, 6.0F, true);
        int wooden = DigTiming.ticksToBreak(1.5F, 2.0F, true);

        assertEquals(23, wooden, "stone at wooden speed 2 should be 22.5 ticks rounded up");
        assertTrue(wooden > iron, "a wooden pickaxe must be slower than an iron one");
    }

    @Test
    void aHarderBlockTakesProportionallyLonger() {
        assertEquals(15, DigTiming.ticksToBreak(3.0F, 6.0F, true), "deepslate is twice as hard as stone");
    }

    @Test
    void theWrongToolIsAboutThreeTimesSlowerThanTheRightOne() {
        int right = DigTiming.ticksToBreak(1.5F, 1.0F, true);
        int wrong = DigTiming.ticksToBreak(1.5F, 1.0F, false);

        assertEquals(45, right, "bare speed 1 on stone with the right tool is 45 ticks");
        assertEquals(150, wrong, "bare speed 1 on stone with the wrong tool is 150 ticks");
    }

    @Test
    void aToolSpeedBelowOneIsTreatedAsOne() {
        assertEquals(DigTiming.ticksToBreak(1.5F, 1.0F, true), DigTiming.ticksToBreak(1.5F, 0.0F, true), "a zero speed must not divide by zero");
        assertEquals(DigTiming.ticksToBreak(1.5F, 1.0F, true), DigTiming.ticksToBreak(1.5F, -3.0F, true), "a negative speed counts as the minimum speed");
    }

    @Test
    void veryEasyBlocksStillTakeAtLeastTheMinimum() {
        assertEquals(DigTiming.MIN_TICKS, DigTiming.ticksToBreak(0.0F, 6.0F, true), "an instant block still takes the minimum");
        assertEquals(DigTiming.MIN_TICKS, DigTiming.ticksToBreak(0.5F, 8.0F, true), "dirt with a good shovel is clamped to the minimum");
    }

    @Test
    void veryHardBlocksNeverTakeLongerThanTheMaximum() {
        assertEquals(DigTiming.MAX_TICKS, DigTiming.ticksToBreak(50.0F, 1.0F, false), "obsidian-class hardness with a bad tool is clamped");
        assertEquals(DigTiming.MAX_TICKS, DigTiming.ticksToBreak(1000.0F, 1.0F, true), "an absurd hardness is clamped");
    }

    @Test
    void theCrackStageClimbsFromZeroToNineAsProgressApproachesTheRequiredTicks() {
        assertEquals(0, DigTiming.crackStage(0, 20), "nothing done yet shows the first crack stage");
        assertEquals(5, DigTiming.crackStage(10, 20), "half done shows stage five");
        assertEquals(9, DigTiming.crackStage(19, 20), "almost done shows the last stage");
        assertEquals(9, DigTiming.crackStage(20, 20), "finished stays at the last stage");
        assertEquals(9, DigTiming.crackStage(99, 20), "overshooting never exceeds the last stage");
    }

    @Test
    void theCrackStageHandlesDegenerateInputs() {
        assertEquals(DigTiming.CRACK_STAGES - 1, DigTiming.crackStage(0, 0), "no required ticks is treated as finished");
        assertEquals(0, DigTiming.crackStage(-4, 20), "negative progress is the first stage");
    }
}
