package com.dorosz.dropzone.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class SparringRingToneTest {
    @Test
    void theBellThatMayBeRungShowsGo() {
        assertEquals(SparringRingTone.GO, SparringRingTone.of(true, true, false, false));
        assertEquals(SparringRingTone.GO, SparringRingTone.of(true, true, true, false));
    }

    @Test
    void anOwnerWhoMarkedReadyWaitsForTheOthers() {
        assertEquals(SparringRingTone.WAITING, SparringRingTone.of(true, true, true, true));
        assertEquals(SparringRingTone.GO, SparringRingTone.of(true, true, false, true));
    }

    @Test
    void aBoardThatIsNotFullCannotBeRung() {
        assertEquals(SparringRingTone.UNAVAILABLE, SparringRingTone.of(true, false, false, false));
        assertEquals(SparringRingTone.UNAVAILABLE, SparringRingTone.of(true, false, true, true));
    }

    @Test
    void aMatchUnderWayShowsLiveWhateverElseHolds() {
        assertEquals(SparringRingTone.LIVE, SparringRingTone.of(false, false, false, false));
        assertEquals(SparringRingTone.LIVE, SparringRingTone.of(false, true, true, true));
    }

    @Test
    void everyToneIsToldApartByItsBorderAndOnlyThePressableOnesLightUpUnderTheMouse() {
        SparringRingTone[] tones = SparringRingTone.values();
        for (int first = 0; first < tones.length; first++) {
            for (int second = first + 1; second < tones.length; second++) {
                assertNotEquals(tones[first].border(), tones[second].border());
            }
        }
        assertNotEquals(SparringRingTone.GO.fill(false), SparringRingTone.GO.fill(true));
        assertNotEquals(SparringRingTone.WAITING.fill(false), SparringRingTone.WAITING.fill(true));
        assertNotEquals(SparringRingTone.PLAIN.fill(false), SparringRingTone.PLAIN.fill(true));
        assertEquals(SparringRingTone.LIVE.fill(false), SparringRingTone.LIVE.fill(true));
        assertEquals(SparringRingTone.UNAVAILABLE.fill(false), SparringRingTone.UNAVAILABLE.fill(true));
    }
}
