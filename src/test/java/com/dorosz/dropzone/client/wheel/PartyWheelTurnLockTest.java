package com.dorosz.dropzone.client.wheel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyWheelTurnLockTest {
    private static double turnPerPixelWithVanillaFormula(double sensitivity) {
        double scaled = sensitivity * 0.6F + 0.2F;
        return scaled * scaled * scaled * 8.0D;
    }

    @Test
    void theLockSensitivityTurnsTheCameraByNothingUnderVanillasSensitivityFormula() {
        assertTrue(Math.abs(turnPerPixelWithVanillaFormula(PartyWheelTurnLock.NO_TURN_SENSITIVITY)) < 1.0E-30D);
    }

    @Test
    void theLowestSensitivityTheOptionsScreenAllowsStillTurnsTheCamera() {
        assertTrue(turnPerPixelWithVanillaFormula(0.0D) > 0.01D);
    }
}
