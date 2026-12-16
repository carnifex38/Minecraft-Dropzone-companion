package com.dorosz.dropzone.client.gui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InventoryPanelArtTest {
    @Test
    void theClearedStatsAreaLeavesTheBevelledBorderOfThePanelUntouched() {
        assertTrue(InventoryPanelArt.STATS_AREA_LEFT >= InventoryPanelArt.LEFT_AND_TOP_HIGHLIGHT_WIDTH);
        assertTrue(InventoryPanelArt.STATS_AREA_TOP >= InventoryPanelArt.LEFT_AND_TOP_HIGHLIGHT_WIDTH);
        assertTrue(
                InventoryPanelArt.STATS_AREA_RIGHT <= InventoryPanelArt.PANEL_WIDTH - InventoryPanelArt.RIGHT_AND_BOTTOM_SHADOW_WIDTH,
                "painting up to the panel's right edge erases the shadow beside the stats"
        );
        assertTrue(InventoryPanelArt.STATS_AREA_BOTTOM <= InventoryPanelArt.PANEL_HEIGHT - InventoryPanelArt.RIGHT_AND_BOTTOM_SHADOW_WIDTH);
    }

    @Test
    void theClearedStatsAreaStillCoversTheVanillaCraftingArtItHides() {
        assertTrue(InventoryPanelArt.STATS_AREA_LEFT <= InventoryPanelArt.VANILLA_CRAFTING_ART_LEFT);
        assertTrue(InventoryPanelArt.STATS_AREA_TOP <= InventoryPanelArt.VANILLA_CRAFTING_ART_TOP);
        assertTrue(InventoryPanelArt.STATS_AREA_RIGHT >= InventoryPanelArt.VANILLA_CRAFTING_ART_RIGHT);
        assertTrue(InventoryPanelArt.STATS_AREA_BOTTOM >= InventoryPanelArt.VANILLA_CRAFTING_ART_BOTTOM);
    }
}
