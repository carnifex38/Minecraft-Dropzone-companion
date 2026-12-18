package com.dorosz.dropzone.client.wheel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClickedSelectionTest {
    private static final WheelHit STANCE = WheelHit.order(PartyOrder.STANCE);
    private static final WheelHit HOLD = WheelHit.order(PartyOrder.HOLD);

    @Test
    void withoutAClickAReleaseAlwaysGivesItsOrder() {
        ClickedSelection clicks = new ClickedSelection();
        assertFalse(clicks.releaseRepeatsTheClick(STANCE));
        assertFalse(clicks.releaseRepeatsTheClick(WheelHit.hub(2)));
        assertFalse(clicks.releaseRepeatsTheClick(WheelHit.NONE));
    }

    @Test
    void releasingOnTheSliceThatWasClickedDoesNotGiveTheOrderTwice() {
        ClickedSelection clicks = new ClickedSelection();
        clicks.clicked(STANCE);
        clicks.cursorOver(STANCE);
        assertTrue(clicks.releaseRepeatsTheClick(STANCE));
    }

    @Test
    void releasingOnAnotherSliceStillGivesThatOrder() {
        ClickedSelection clicks = new ClickedSelection();
        clicks.clicked(STANCE);
        assertFalse(clicks.releaseRepeatsTheClick(HOLD));
        assertFalse(clicks.releaseRepeatsTheClick(WheelHit.hub(1)));
    }

    @Test
    void leavingTheClickedSliceAndComingBackMakesTheReleaseCount() {
        ClickedSelection clicks = new ClickedSelection();
        clicks.clicked(STANCE);
        clicks.cursorOver(HOLD);
        clicks.cursorOver(STANCE);
        assertFalse(clicks.releaseRepeatsTheClick(STANCE));
    }

    @Test
    void aClickOnACompanionSegmentIsRememberedLikeAClickOnAnOrder() {
        ClickedSelection clicks = new ClickedSelection();
        clicks.clicked(WheelHit.hub(2));
        assertTrue(clicks.releaseRepeatsTheClick(WheelHit.hub(2)));
        assertFalse(clicks.releaseRepeatsTheClick(WheelHit.hub(3)));
    }

    @Test
    void aSecondClickReplacesTheFirst() {
        ClickedSelection clicks = new ClickedSelection();
        clicks.clicked(STANCE);
        clicks.cursorOver(HOLD);
        clicks.clicked(HOLD);
        assertTrue(clicks.releaseRepeatsTheClick(HOLD));
        assertFalse(clicks.releaseRepeatsTheClick(STANCE));
    }

    @Test
    void resettingForgetsTheClick() {
        ClickedSelection clicks = new ClickedSelection();
        clicks.clicked(STANCE);
        clicks.reset();
        assertFalse(clicks.releaseRepeatsTheClick(STANCE));
    }
}
