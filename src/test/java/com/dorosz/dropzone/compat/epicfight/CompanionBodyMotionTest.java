package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.Body;
import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.BodySnapshot;
import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.Hands;
import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.HandsSnapshot;
import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.ItemInUse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionBodyMotionTest {

    private static final double STILL = 0.0D;
    private static final double WALKING_PACE = 0.198D;
    private static final double RUNNING_PACE = 0.285D;
    private static final double BETWEEN_WALK_AND_RUN = 0.225D;
    private static final double ONE_STEP_DOWN = 0.42D;
    private static final double A_LONG_DROP = 0.9D;

    private static BodySnapshot underWayAt(double usualPace, boolean wasRunning) {
        return new BodySnapshot(false, false, false, false, true, false, false, false, 0.0D, true, usualPace, wasRunning);
    }

    private static BodySnapshot halted(double usualPace, boolean wasRunning) {
        return new BodySnapshot(false, false, false, false, true, false, false, false, 0.0D, false, usualPace, wasRunning);
    }

    private static BodySnapshot offTheGround(boolean onClimbable, boolean inLiquid, boolean knockedIntoTheAir, double blocksFallen) {
        return new BodySnapshot(false, false, false, false, false, onClimbable, inLiquid, knockedIntoTheAir, blocksFallen, false, STILL, false);
    }

    private static HandsSnapshot hands(ItemInUse itemInUse, boolean loadedCrossbow, boolean swinging) {
        return new HandsSnapshot(false, false, itemInUse, loadedCrossbow, swinging);
    }

    @Test
    void aCompanionThatIsNotUnderWayStandsWhateverItsRecentPace() {
        assertEquals(Body.STANDING, CompanionBodyMotion.bodyOf(halted(STILL, false)));
        assertEquals(Body.STANDING, CompanionBodyMotion.bodyOf(halted(RUNNING_PACE, true)));
    }

    @Test
    void anOrdinaryPaceIsAWalkAndAFastOneARun() {
        assertEquals(Body.WALKING, CompanionBodyMotion.bodyOf(underWayAt(WALKING_PACE, false)));
        assertEquals(Body.RUNNING, CompanionBodyMotion.bodyOf(underWayAt(RUNNING_PACE, false)));
    }

    @Test
    void aPaceBetweenWalkAndRunKeepsWhateverTheCompanionWasDoing() {
        assertEquals(Body.WALKING, CompanionBodyMotion.bodyOf(underWayAt(BETWEEN_WALK_AND_RUN, false)));
        assertEquals(Body.RUNNING, CompanionBodyMotion.bodyOf(underWayAt(BETWEEN_WALK_AND_RUN, true)));
        assertFalse(CompanionBodyMotion.isRunning(WALKING_PACE, true));
        assertTrue(CompanionBodyMotion.isRunning(RUNNING_PACE, false));
    }

    @Test
    void aCompanionSettingOffWalksUntilItsPaceIsKnown() {
        assertEquals(Body.WALKING, CompanionBodyMotion.bodyOf(underWayAt(STILL, false)));
    }

    @Test
    void defeatAndSleepComeBeforeEverythingElse() {
        BodySnapshot defeatedInBed = new BodySnapshot(true, true, true, true, false, true, true, true, A_LONG_DROP, true, RUNNING_PACE, true);
        assertEquals(Body.DEFEATED, CompanionBodyMotion.bodyOf(defeatedInBed));
        BodySnapshot asleep = new BodySnapshot(false, true, false, false, true, false, false, false, 0.0D, false, STILL, false);
        assertEquals(Body.ASLEEP, CompanionBodyMotion.bodyOf(asleep));
    }

    @Test
    void aRiderSitsOnAMountOrInAVehicle() {
        BodySnapshot onAHorse = new BodySnapshot(false, false, true, true, false, false, false, false, 0.0D, true, RUNNING_PACE, false);
        BodySnapshot inABoat = new BodySnapshot(false, false, true, false, false, false, true, false, 0.0D, true, RUNNING_PACE, false);
        assertEquals(Body.RIDING_A_MOUNT, CompanionBodyMotion.bodyOf(onAHorse));
        assertEquals(Body.SEATED_IN_A_VEHICLE, CompanionBodyMotion.bodyOf(inABoat));
    }

    @Test
    void offTheGroundTheCompanionClimbsFloatsOrFalls() {
        assertEquals(Body.CLIMBING, CompanionBodyMotion.bodyOf(offTheGround(true, false, false, 0.0D)));
        assertEquals(Body.CLIMBING, CompanionBodyMotion.bodyOf(offTheGround(true, true, false, A_LONG_DROP)));
        assertEquals(Body.AFLOAT, CompanionBodyMotion.bodyOf(offTheGround(false, true, false, A_LONG_DROP)));
        assertEquals(Body.FALLING, CompanionBodyMotion.bodyOf(offTheGround(false, false, false, A_LONG_DROP)));
        assertEquals(Body.FALLING, CompanionBodyMotion.bodyOf(offTheGround(false, false, true, 0.0D)));
    }

    @Test
    void aSingleStepDownIsNotAFall() {
        assertEquals(Body.STANDING, CompanionBodyMotion.bodyOf(offTheGround(false, false, false, ONE_STEP_DOWN)));
    }

    @Test
    void standingOnALadderOrInShallowWaterIsStillStanding() {
        BodySnapshot footOfALadder = new BodySnapshot(false, false, false, false, true, true, false, false, 0.0D, false, STILL, false);
        BodySnapshot wading = new BodySnapshot(false, false, false, false, true, false, true, false, 0.0D, true, WALKING_PACE, false);
        assertEquals(Body.STANDING, CompanionBodyMotion.bodyOf(footOfALadder));
        assertEquals(Body.WALKING, CompanionBodyMotion.bodyOf(wading));
    }

    @Test
    void theItemInUseDecidesWhatTheHandsDo() {
        assertEquals(Hands.GUARDING, CompanionBodyMotion.handsOf(hands(ItemInUse.SHIELD, false, true)));
        assertEquals(Hands.DRAWING_A_BOW, CompanionBodyMotion.handsOf(hands(ItemInUse.BOW, false, false)));
        assertEquals(Hands.LOADING_A_CROSSBOW, CompanionBodyMotion.handsOf(hands(ItemInUse.CROSSBOW, false, false)));
        assertEquals(Hands.DRINKING, CompanionBodyMotion.handsOf(hands(ItemInUse.DRINK, false, false)));
        assertEquals(Hands.EATING, CompanionBodyMotion.handsOf(hands(ItemInUse.FOOD, false, false)));
    }

    @Test
    void aLoadedCrossbowIsHeldAtAimAndAnArmSwingShowsOtherwise() {
        assertEquals(Hands.AIMING_A_LOADED_CROSSBOW, CompanionBodyMotion.handsOf(hands(ItemInUse.NOTHING, true, true)));
        assertEquals(Hands.SWINGING, CompanionBodyMotion.handsOf(hands(ItemInUse.NOTHING, false, true)));
        assertEquals(Hands.SWINGING, CompanionBodyMotion.handsOf(hands(ItemInUse.SOMETHING_ELSE, false, true)));
        assertEquals(Hands.FOLLOWING_THE_BODY, CompanionBodyMotion.handsOf(hands(ItemInUse.NOTHING, false, false)));
    }

    @Test
    void aDefeatedOrSleepingCompanionDoesNothingWithItsHands() {
        assertEquals(Hands.FOLLOWING_THE_BODY, CompanionBodyMotion.handsOf(new HandsSnapshot(true, false, ItemInUse.SHIELD, true, true)));
        assertEquals(Hands.FOLLOWING_THE_BODY, CompanionBodyMotion.handsOf(new HandsSnapshot(false, true, ItemInUse.BOW, true, true)));
    }
}
