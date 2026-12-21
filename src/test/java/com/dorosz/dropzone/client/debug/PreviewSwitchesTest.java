package com.dorosz.dropzone.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PreviewSwitchesTest {
    private static final String MARKER = "marker at 10 64 10";
    private static final String OTHER_MARKER = "marker at 20 64 20";

    private PreviewSwitches<String> switches;

    @BeforeEach
    void freshSwitches() {
        this.switches = new PreviewSwitches<>();
    }

    @Test
    void theChestReachIsHiddenByDefault() {
        assertFalse(this.switches.showsChestReach(MARKER));
        assertFalse(this.switches.isChestReachSwitchOn(MARKER));
        assertFalse(this.switches.isPreviewOn(MARKER));
    }

    @Test
    void showPreviewAloneDoesNotShowTheChestReach() {
        this.switches.togglePreview(MARKER);

        assertTrue(this.switches.isPreviewOn(MARKER));
        assertFalse(this.switches.showsChestReach(MARKER));
    }

    @Test
    void theChestReachSwitchAloneDrawsNothing() {
        this.switches.toggleChestReach(MARKER);

        assertTrue(this.switches.isChestReachSwitchOn(MARKER));
        assertFalse(this.switches.showsChestReach(MARKER));
    }

    @Test
    void theChestReachShowsOnlyWithBothSwitchesOn() {
        this.switches.togglePreview(MARKER);
        this.switches.toggleChestReach(MARKER);

        assertTrue(this.switches.showsChestReach(MARKER));
    }

    @Test
    void turningShowPreviewOffHidesTheReachButRemembersItsSwitch() {
        this.switches.togglePreview(MARKER);
        this.switches.toggleChestReach(MARKER);
        this.switches.togglePreview(MARKER);

        assertFalse(this.switches.showsChestReach(MARKER));
        assertTrue(this.switches.isChestReachSwitchOn(MARKER));

        this.switches.togglePreview(MARKER);

        assertTrue(this.switches.showsChestReach(MARKER));
    }

    @Test
    void togglesReportTheNewState() {
        assertTrue(this.switches.toggleChestReach(MARKER));
        assertFalse(this.switches.toggleChestReach(MARKER));
        assertFalse(this.switches.isChestReachSwitchOn(MARKER));
        assertTrue(this.switches.togglePreview(MARKER));
        assertFalse(this.switches.togglePreview(MARKER));
    }

    @Test
    void markersAreIndependent() {
        this.switches.togglePreview(MARKER);
        this.switches.toggleChestReach(MARKER);
        this.switches.togglePreview(OTHER_MARKER);

        assertTrue(this.switches.showsChestReach(MARKER));
        assertFalse(this.switches.showsChestReach(OTHER_MARKER));
    }

    @Test
    void previewKeysListsOnlyMarkersWithShowPreviewOn() {
        this.switches.togglePreview(MARKER);
        this.switches.toggleChestReach(OTHER_MARKER);

        assertEquals(Set.of(MARKER), this.switches.previewKeys());
    }

    @Test
    void clearForgetsBothSwitches() {
        this.switches.togglePreview(MARKER);
        this.switches.toggleChestReach(MARKER);

        this.switches.clear();
        this.switches.togglePreview(MARKER);

        assertFalse(this.switches.isChestReachSwitchOn(MARKER));
        assertFalse(this.switches.showsChestReach(MARKER));
    }
}
