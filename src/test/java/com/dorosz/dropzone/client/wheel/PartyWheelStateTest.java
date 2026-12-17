package com.dorosz.dropzone.client.wheel;

import com.dorosz.dropzone.client.wheel.PartyWheelState.Phase;
import com.dorosz.dropzone.client.wheel.PartyWheelState.Transition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyWheelStateTest {
    private static final long THRESHOLD = 150L;

    private static final long GRACE = 250L;

    private final PartyWheelState state = new PartyWheelState(THRESHOLD, GRACE);

    private Transition update(boolean keyDown, long now) {
        return this.state.update(keyDown, false, true, now);
    }

    @Test
    void aKeyThatIsNeverPressedDoesNothing() {
        assertEquals(Transition.NONE, update(false, 0L));
        assertEquals(Phase.IDLE, this.state.phase());
    }

    @Test
    void aQuickPressAndReleaseIsATapAndNeverOpensTheWheel() {
        assertEquals(Transition.NONE, update(true, 1000L));
        assertEquals(Phase.HELD, this.state.phase());
        assertEquals(Transition.NONE, update(true, 1100L));
        assertEquals(Transition.TAPPED, update(false, 1120L));
        assertFalse(this.state.isOpen());
        assertEquals(Phase.IDLE, this.state.phase());
    }

    @Test
    void holdingPastTheThresholdOpensTheWheelOnceAndReleasingClosesIt() {
        update(true, 1000L);
        assertEquals(Transition.NONE, update(true, 1149L));
        assertEquals(Transition.OPENED, update(true, 1150L));
        assertTrue(this.state.isOpen());
        assertEquals(Transition.NONE, update(true, 2000L));
        assertEquals(Transition.RELEASED, update(false, 2050L));
        assertFalse(this.state.isOpen());
    }

    @Test
    void aLatePolledReleaseOfALongHoldThatNeverOpenedStillCountsAsATap() {
        update(true, 1000L);
        assertEquals(Transition.TAPPED, update(false, 1400L));
    }

    @Test
    void theWheelCanBeOpenedAgainAfterItClosed() {
        update(true, 0L);
        update(true, 200L);
        update(false, 300L);
        assertEquals(Transition.NONE, update(true, 400L));
        assertEquals(Transition.OPENED, update(true, 600L));
    }

    @Test
    void aScreenOpeningWhileTheWheelIsOpenCancelsItAndTheStillHeldKeyDoesNotReopenIt() {
        update(true, 0L);
        update(true, 200L);
        assertEquals(Transition.CANCELLED, this.state.update(true, true, true, 250L));
        assertFalse(this.state.isOpen());
        assertEquals(Phase.WAITING_FOR_RELEASE, this.state.phase());
        assertEquals(Transition.NONE, update(true, 300L));
        assertEquals(Transition.NONE, update(true, 900L));
        assertFalse(this.state.isOpen());
        assertEquals(Transition.NONE, update(false, 1000L));
        assertEquals(Phase.IDLE, this.state.phase());
    }

    @Test
    void anInterruptionWhileHeldButNotYetOpenGivesNeitherATapNorAnOpening() {
        update(true, 0L);
        assertEquals(Transition.NONE, this.state.update(true, true, true, 50L));
        assertEquals(Transition.NONE, update(false, 80L));
        assertEquals(Phase.IDLE, this.state.phase());
    }

    @Test
    void anInterruptionWithTheKeyAlreadyUpGoesStraightBackToIdle() {
        update(true, 0L);
        update(true, 200L);
        assertEquals(Transition.CANCELLED, this.state.update(false, true, true, 250L));
        assertEquals(Phase.IDLE, this.state.phase());
    }

    @Test
    void clicksAreGuardedFromThePressThroughTheOpenWheelAndForAShortGraceAfterRelease() {
        assertFalse(this.state.guardsInteractions(0L));
        update(true, 1000L);
        assertTrue(this.state.guardsInteractions(1010L));
        update(true, 1150L);
        assertTrue(this.state.guardsInteractions(2000L));
        update(false, 2100L);
        assertTrue(this.state.guardsInteractions(2100L));
        assertTrue(this.state.guardsInteractions(2349L));
        assertFalse(this.state.guardsInteractions(2350L));
    }

    @Test
    void aTapGuardsClicksOnlyWhileTheKeyWasHeldAndLeavesNoGrace() {
        update(true, 1000L);
        update(false, 1060L);
        assertFalse(this.state.guardsInteractions(1060L));
        assertFalse(this.state.guardsInteractions(1100L));
    }

    @Test
    void cancellingAnOpenWheelAlsoLeavesTheGrace() {
        update(true, 0L);
        update(true, 200L);
        this.state.update(true, true, true, 300L);
        assertTrue(this.state.guardsInteractions(500L));
        assertFalse(this.state.guardsInteractions(550L));
    }

    @Test
    void aRefusedPressGuardsNothing() {
        this.state.update(true, false, false, 0L);
        assertFalse(this.state.guardsInteractions(10L));
    }

    @Test
    void pressingWithNoCompanionsFollowingIsRefusedOnceAndNeverOpens() {
        assertEquals(Transition.REFUSED, this.state.update(true, false, false, 0L));
        assertEquals(Transition.NONE, this.state.update(true, false, true, 400L));
        assertFalse(this.state.isOpen());
        assertEquals(Transition.NONE, this.state.update(false, false, true, 500L));
        assertEquals(Phase.IDLE, this.state.phase());
    }
}
