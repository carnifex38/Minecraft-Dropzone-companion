package com.dorosz.dropzone;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DebugSettingsTest {
    @Test
    void scopesPathDebugToIndividualPlayers() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        try {
            assertTrue(DebugSettings.togglePathDebug(first));
            assertTrue(DebugSettings.isPathDebugEnabled(first));
            assertFalse(DebugSettings.isPathDebugEnabled(second));
            assertTrue(DebugSettings.hasPathDebugViewers());
            assertFalse(DebugSettings.togglePathDebug(first));
            assertFalse(DebugSettings.hasPathDebugViewers());
        } finally {
            DebugSettings.disablePathDebug(first);
            DebugSettings.disablePathDebug(second);
        }
    }
}
