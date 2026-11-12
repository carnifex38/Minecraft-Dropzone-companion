package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.client.gui.CanvasLayout.Cluster;
import com.dorosz.dropzone.client.gui.CanvasLayout.ContentKind;
import com.dorosz.dropzone.client.gui.CanvasLayout.Panel;
import com.dorosz.dropzone.client.gui.CanvasLayout.RailMode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanvasLayoutTest {
    private static final int SMALLEST_WIDTH = 320;
    private static final int LARGEST_WIDTH = 1600;
    private static final int SMALLEST_HEIGHT = 240;
    private static final int LARGEST_HEIGHT = 900;

    @Test
    void theReferenceCanvasKeepsTheOriginalCardCluster() {
        Cluster cluster = CanvasLayout.cluster(640, 360, ContentKind.CARD);
        assertEquals(RailMode.FULL, cluster.rail());
        assertEquals(69, cluster.railX());
        assertEquals(211, cluster.cardX());
        assertEquals(360, cluster.cardWidth());
        assertEquals(12, cluster.titleY());
        assertEquals(34, cluster.panelTop());
        assertEquals(350, cluster.panelBottom());
        assertFalse(cluster.tight());
    }

    @Test
    void theReferenceCanvasKeepsTheOriginalWorkCluster() {
        Cluster cluster = CanvasLayout.cluster(640, 360, ContentKind.WORK);
        assertEquals(RailMode.FULL, cluster.rail());
        assertEquals(10, cluster.railX());
        assertEquals(150, cluster.workListWidth());
        assertEquals(152, cluster.workListX());
        assertEquals(312, cluster.cardX());
        assertEquals(318, cluster.cardWidth());
        assertEquals(630, cluster.contentRight());
    }

    @Test
    void theReferenceCanvasKeepsTheOriginalCustomizeColumns() {
        Cluster cluster = CanvasLayout.cluster(640, 360, ContentKind.CUSTOMIZE);
        assertEquals(52, cluster.railX());
        assertEquals(194, cluster.customizeLeftX());
        assertEquals(190, cluster.customizeLeftWidth());
        assertEquals(408, cluster.customizeRightX());
        assertEquals(180, cluster.customizeRightWidth());
        assertEquals(24, cluster.customizeGap());
    }

    @Test
    void tallerCanvasesCapThePanelAndCenterItVertically() {
        Cluster cluster = CanvasLayout.cluster(960, 540, ContentKind.CARD);
        assertEquals(102, cluster.panelTop());
        assertEquals(462, cluster.panelBottom());
        assertEquals(229, cluster.railX());
    }

    @Test
    void everyCanvasKeepsEveryColumnInsideItsMargins() {
        for (ContentKind kind : ContentKind.values()) {
            for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
                Cluster cluster = CanvasLayout.cluster(width, 360, kind);
                int margin = CanvasLayout.sideMargin(width);
                String where = kind + " at width " + width;
                assertTrue(cluster.railX() >= margin, where + " rail starts at " + cluster.railX());
                assertTrue(cluster.contentRight() <= width - margin, where + " ends at " + cluster.contentRight());
                assertTrue(cluster.contentX() >= cluster.railX() + cluster.railWidth(), where + " content overlaps the rail");
            }
        }
    }

    @Test
    void theRailOnlyLosesItsLabelsAsTheCanvasNarrows() {
        int previousWidth = 0;
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            int railWidth = CanvasLayout.railMode(width).width;
            assertTrue(railWidth >= previousWidth, "the rail shrank when the canvas grew to " + width);
            previousWidth = railWidth;
        }
        assertEquals(RailMode.ICONS, CanvasLayout.railMode(SMALLEST_WIDTH));
        assertEquals(RailMode.ICONS, CanvasLayout.railMode(480));
        assertEquals(RailMode.COMPACT, CanvasLayout.railMode(520));
        assertEquals(RailMode.FULL, CanvasLayout.railMode(533));
        assertEquals(RailMode.FULL, CanvasLayout.railMode(640));
    }

    @Test
    void theWorkListAndCardKeepTheirMinimumsOnEverySupportedWidth() {
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            Cluster cluster = CanvasLayout.cluster(width, 360, ContentKind.WORK);
            assertTrue(cluster.workListWidth() >= CanvasLayout.WORK_LIST_MIN_WIDTH, "work list at width " + width);
            assertTrue(cluster.workListWidth() <= CanvasLayout.WORK_LIST_MAX_WIDTH, "work list at width " + width);
            assertTrue(cluster.cardWidth() >= CanvasLayout.CARD_ABS_MIN_WIDTH, "card at width " + width);
            assertTrue(cluster.cardWidth() <= CanvasLayout.CARD_MAX_WIDTH, "card at width " + width);
            assertEquals(cluster.workListX() + cluster.workListWidth() + cluster.columnGap(), cluster.cardX(), "card position at width " + width);
        }
    }

    @Test
    void theCardReachesItsTargetWidthWheneverTheCanvasAllowsIt() {
        for (int width = 376; width <= LARGEST_WIDTH; width++) {
            Cluster cluster = CanvasLayout.cluster(width, 360, ContentKind.WORK);
            assertTrue(cluster.cardWidth() >= CanvasLayout.CARD_TARGET_MIN_WIDTH, "work card at width " + width + " is " + cluster.cardWidth());
        }
    }

    @Test
    void customizeColumnsKeepTheirMinimumsAndNeverOverlap() {
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            Cluster cluster = CanvasLayout.cluster(width, 360, ContentKind.CUSTOMIZE);
            String where = "customize at width " + width;
            assertTrue(cluster.customizeLeftWidth() >= CanvasLayout.CUSTOMIZE_LEFT_MIN_WIDTH, where);
            assertTrue(cluster.customizeLeftWidth() <= CanvasLayout.CUSTOMIZE_LEFT_MAX_WIDTH, where);
            assertTrue(cluster.customizeRightWidth() >= CanvasLayout.CUSTOMIZE_RIGHT_MIN_WIDTH, where);
            assertTrue(cluster.customizeRightWidth() <= CanvasLayout.CUSTOMIZE_RIGHT_MAX_WIDTH, where);
            assertTrue(cluster.customizeRightX() >= cluster.customizeLeftX() + cluster.customizeLeftWidth() + 1, where);
            assertEquals(cluster.contentRight(), cluster.customizeRightX() + cluster.customizeRightWidth(), where);
        }
    }

    @Test
    void customizeKeepsItsDesignColumnsOnceTheyFitAndSharesTheRestBelow() {
        Cluster roomy = CanvasLayout.cluster(480, 270, ContentKind.CUSTOMIZE);
        assertEquals(190, roomy.customizeLeftWidth());
        assertEquals(180, roomy.customizeRightWidth());
        Cluster tight = CanvasLayout.cluster(427, 240, ContentKind.CUSTOMIZE);
        assertTrue(tight.customizeLeftWidth() < 190 || tight.customizeRightWidth() < 180 || tight.customizeGap() < 24);
        Cluster smallest = CanvasLayout.cluster(320, 240, ContentKind.CUSTOMIZE);
        assertTrue(smallest.customizeLeftWidth() + smallest.customizeGap() + smallest.customizeRightWidth() <= 320 - 2 * 6 - 30 - 6);
    }

    @Test
    void thePanelStaysBetweenTheTitleBandAndTheBottomMargin() {
        for (int height = SMALLEST_HEIGHT; height <= LARGEST_HEIGHT; height++) {
            Cluster cluster = CanvasLayout.cluster(640, height, ContentKind.CARD);
            int bottomMargin = cluster.tight() ? CanvasLayout.TIGHT_BOTTOM_MARGIN : CanvasLayout.ROOMY_BOTTOM_MARGIN;
            int contentTop = cluster.tight() ? CanvasLayout.TIGHT_CONTENT_TOP : CanvasLayout.ROOMY_CONTENT_TOP;
            String where = "height " + height;
            assertTrue(cluster.panelTop() >= contentTop, where);
            assertTrue(cluster.panelBottom() <= height - bottomMargin, where);
            assertTrue(cluster.panelBottom() - cluster.panelTop() >= 190, where + " leaves only " + (cluster.panelBottom() - cluster.panelTop()));
            assertTrue(cluster.panelBottom() - cluster.panelTop() <= CanvasLayout.MAX_PANEL_HEIGHT, where);
            assertTrue(cluster.titleY() + 9 <= cluster.panelTop(), where + " title overlaps the panel");
        }
    }

    @Test
    void shortCanvasesReclaimTheTitleBandAndTallOnesDoNot() {
        Cluster tight = CanvasLayout.cluster(640, 299, ContentKind.CARD);
        assertTrue(tight.tight());
        assertEquals(6, tight.titleY());
        assertEquals(20, tight.panelTop());
        Cluster roomy = CanvasLayout.cluster(640, 300, ContentKind.CARD);
        assertFalse(roomy.tight());
        assertEquals(12, roomy.titleY());
        assertEquals(34, roomy.panelTop());
    }

    @Test
    void theInventoryStaysCenteredWhenNothingHangsOutsideTheCanvas() {
        assertEquals(140, CanvasLayout.inventoryLeft(640, 360, 50));
        assertEquals(140, CanvasLayout.inventoryLeft(640, 360, 0));
        assertEquals(97, CanvasLayout.inventoryTop(360, 166, 0));
        assertEquals(97, CanvasLayout.inventoryTop(360, 166, 78));
    }

    @Test
    void theInventoryShiftsRightJustEnoughToShowItsAccessoryPanel() {
        int left = CanvasLayout.inventoryLeft(427, 360, 52);
        assertEquals(56, left);
        assertTrue(left - 52 >= CanvasLayout.INVENTORY_MARGIN);
        assertTrue(left + 360 <= 427 - CanvasLayout.INVENTORY_MARGIN + 1);
    }

    @Test
    void theInventoryShowsAsMuchOfTheAccessoryPanelAsItCanOnceBothCannotFit() {
        int left = CanvasLayout.inventoryLeft(380, 360, 100);
        assertEquals(380 - 360 - CanvasLayout.INVENTORY_MARGIN, left);
        assertEquals(-20, CanvasLayout.inventoryLeft(320, 360, 0));
    }

    @Test
    void theInventoryMovesUpForABackpackPanelOnlyAsMuchAsNeeded() {
        assertEquals(58, CanvasLayout.inventoryTop(360, 166, 132));
        assertEquals(97, CanvasLayout.inventoryTop(360, 166, 78));
        assertEquals(CanvasLayout.INVENTORY_TITLE_EXTENT + CanvasLayout.INVENTORY_MARGIN, CanvasLayout.inventoryTop(240, 166, 132));
    }

    @Test
    void theBackpackPanelOnlyCountsAsFittingWhenItsSlotsAreOnTheCanvas() {
        int footer = 7;
        assertTrue(CanvasLayout.bottomPanelFits(360, 166, 132, footer));
        assertTrue(CanvasLayout.bottomPanelFits(256, 166, 78, footer));
        assertFalse(CanvasLayout.bottomPanelFits(256, 166, 132, footer));
        assertFalse(CanvasLayout.bottomPanelFits(240, 166, 132, footer));
        assertTrue(CanvasLayout.bottomPanelFits(240, 166, 0, footer));
    }

    @Test
    void aDialogKeepsItsDesiredSizeAndTopMarginWhenItFits() {
        Panel panel = CanvasLayout.dialog(640, 360, 280, 276);
        assertEquals(180, panel.left());
        assertEquals(42, panel.top());
        assertEquals(280, panel.width());
        assertEquals(276, panel.height());
        Panel crowded = CanvasLayout.dialog(640, 360, 260, 312);
        assertEquals(CanvasLayout.DIALOG_ROOMY_TOP_MARGIN, crowded.top());
        assertEquals(312, crowded.height());
    }

    @Test
    void aDialogShrinksToTheCanvasInsteadOfRunningOffIt() {
        for (int height = SMALLEST_HEIGHT; height <= 480; height++) {
            for (int width = SMALLEST_WIDTH; width <= 700; width += 7) {
                Panel panel = CanvasLayout.dialog(width, height, 280, 400);
                String where = "dialog on " + width + "x" + height;
                assertTrue(panel.left() >= CanvasLayout.sideMargin(width), where);
                assertTrue(panel.right() <= width - CanvasLayout.sideMargin(width), where);
                assertTrue(panel.top() >= CanvasLayout.DIALOG_TIGHT_TOP_MARGIN, where);
                assertTrue(panel.bottom() <= height - CanvasLayout.DIALOG_BOTTOM_MARGIN, where);
            }
        }
        assertEquals(328, CanvasLayout.dialog(640, 360, 280, 354).height());
        assertEquals(224, CanvasLayout.dialog(427, 240, 260, 404).height());
    }
}
