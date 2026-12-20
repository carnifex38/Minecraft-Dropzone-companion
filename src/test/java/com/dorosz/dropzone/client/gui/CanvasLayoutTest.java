package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.client.gui.CanvasLayout.Cluster;
import com.dorosz.dropzone.client.gui.CanvasLayout.ContentKind;
import com.dorosz.dropzone.client.gui.CanvasLayout.Panel;
import com.dorosz.dropzone.client.gui.CanvasLayout.RailMode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanvasLayoutTest {
    private static final float UNSCALED = 1.0F;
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
    void theBehaviorCardIsThePlainCardOnEveryCanvasTooNarrowForFourBoxesOfTheSmallestText() {
        assertEquals(374, CanvasLayout.BEHAVIOR_WIDE_CARD_MIN_WIDTH);
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            Cluster behavior = CanvasLayout.cluster(width, 360, ContentKind.BEHAVIOR);
            if (behavior.cardWidth() > CanvasLayout.CARD_MAX_WIDTH) {
                assertTrue(behavior.cardWidth() >= CanvasLayout.BEHAVIOR_WIDE_CARD_MIN_WIDTH, "a widened card is too narrow at width " + width);
            } else {
                assertEquals(CanvasLayout.cluster(width, 360, ContentKind.CARD), behavior,
                        "the Behavior card differs from the plain card at width " + width);
            }
        }
        assertEquals(CanvasLayout.cluster(SMALLEST_WIDTH, SMALLEST_HEIGHT, ContentKind.CARD),
                CanvasLayout.cluster(SMALLEST_WIDTH, SMALLEST_HEIGHT, ContentKind.BEHAVIOR));
        assertTrue(CanvasLayout.cluster(640, 360, ContentKind.BEHAVIOR).cardWidth() > CanvasLayout.CARD_MAX_WIDTH);
    }

    @Test
    void theBehaviorCardFillsTheReferenceCanvasSoFourColumnsFit() {
        Cluster reference = CanvasLayout.cluster(640, 360, ContentKind.BEHAVIOR);
        assertEquals(478, reference.cardWidth());
        assertEquals(10, reference.railX());
        assertEquals(630, reference.contentRight());
        assertEquals(34, reference.panelTop());
        assertEquals(350, reference.panelBottom());
        assertEquals(CanvasLayout.cluster(640, 360, ContentKind.CARD).panelTop(), reference.panelTop());
    }

    @Test
    void theBehaviorCardOnlyGrowsWhenFourBoxesOfTheSmallestTextFitInIt() {
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            Cluster plain = CanvasLayout.cluster(width, 360, ContentKind.CARD);
            Cluster behavior = CanvasLayout.cluster(width, 360, ContentKind.BEHAVIOR);
            int inner = behavior.cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
            if (behavior.cardWidth() > plain.cardWidth()) {
                assertEquals(4, CanvasLayout.choiceColumns(inner, CanvasLayout.textScale(3)), "a wider Behavior card at width " + width + " should hold four columns");
                assertTrue(behavior.cardWidth() <= CanvasLayout.BEHAVIOR_WIDE_CARD_MAX_WIDTH, "too wide at " + width);
            } else {
                assertEquals(plain.cardWidth(), behavior.cardWidth(), "the Behavior card should match the plain card at width " + width);
            }
        }
    }

    @Test
    void theReferenceBehaviorCardLaysOutFourColumnsAndANarrowerOneTwoByTwo() {
        int referenceInner = CanvasLayout.cluster(640, 360, ContentKind.BEHAVIOR).cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
        assertEquals(2, CanvasLayout.choiceColumns(referenceInner, UNSCALED));
        assertEquals(4, CanvasLayout.choiceColumns(referenceInner, CanvasLayout.textScale(3)));
        assertEquals(108, CanvasLayout.choiceColumnWidth(referenceInner, 4));
        int narrowerInner = CanvasLayout.cluster(533, 300, ContentKind.BEHAVIOR).cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
        assertEquals(2, CanvasLayout.choiceColumns(narrowerInner, UNSCALED));
        assertEquals(2, CanvasLayout.choiceColumns(narrowerInner, CanvasLayout.textScale(3)));
        assertEquals(163, CanvasLayout.choiceColumnWidth(narrowerInner, 2));
        int wideInner = CanvasLayout.cluster(960, 540, ContentKind.BEHAVIOR).cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
        assertEquals(4, CanvasLayout.choiceColumns(wideInner, UNSCALED));
        assertEquals(1, CanvasLayout.choiceColumns(CanvasLayout.cluster(SMALLEST_WIDTH, SMALLEST_HEIGHT, ContentKind.BEHAVIOR).cardWidth()
                - 2 * CanvasLayout.CARD_INNER_PADDING, UNSCALED));
    }

    @Test
    void choiceColumnCountsSwitchAtTheirExactThresholds() {
        assertEquals(4, CanvasLayout.choiceColumns(474, UNSCALED));
        assertEquals(2, CanvasLayout.choiceColumns(473, UNSCALED));
        assertEquals(2, CanvasLayout.choiceColumns(262, UNSCALED));
        assertEquals(1, CanvasLayout.choiceColumns(261, UNSCALED));
        float twoThirds = CanvasLayout.textScale(3);
        assertEquals(4, CanvasLayout.choiceColumns(346, twoThirds));
        assertEquals(2, CanvasLayout.choiceColumns(345, twoThirds));
        assertEquals(2, CanvasLayout.choiceColumns(198, twoThirds));
        assertEquals(1, CanvasLayout.choiceColumns(197, twoThirds));
    }

    @Test
    void twoTogglesShareARowOnlyWhenTheWidestLabelAndItsSwitchFitInHalfTheRow() {
        int widestLabel = 90;
        int needed = 2 * CanvasLayout.toggleWidthShowing(widestLabel) + CanvasLayout.TOGGLE_COLUMN_GAP;
        assertEquals(2, CanvasLayout.toggleColumns(needed, widestLabel));
        assertEquals(1, CanvasLayout.toggleColumns(needed - 1, widestLabel));
        assertEquals(widestLabel, CanvasLayout.toggleLabelSpace(CanvasLayout.toggleWidthShowing(widestLabel)));
    }

    @Test
    void theBehaviorTogglesSitSideBySideOnTheReferenceCanvasAndStackOnTheSmallest() {
        int widestLabel = 90;
        int referenceInner = CanvasLayout.cluster(640, 360, ContentKind.BEHAVIOR).cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
        assertEquals(2, CanvasLayout.toggleColumns(referenceInner, widestLabel));
        int smallestInner = CanvasLayout.cluster(SMALLEST_WIDTH, SMALLEST_HEIGHT, ContentKind.BEHAVIOR).cardWidth()
                - 2 * CanvasLayout.CARD_INNER_PADDING;
        assertEquals(1, CanvasLayout.toggleColumns(smallestInner, widestLabel));
    }

    @Test
    void toggleColumnsKeepEveryLabelWholeNeverOverlapAndEndAtTheRightEdgeOfTheRow() {
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            int inner = CanvasLayout.cluster(width, 360, ContentKind.BEHAVIOR).cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
            for (int widestLabel = 20; widestLabel <= 160; widestLabel += 10) {
                int columns = CanvasLayout.toggleColumns(inner, widestLabel);
                String where = "canvas width " + width + ", widest label " + widestLabel;
                int previousRight = 0;
                for (int column = 0; column < columns; column++) {
                    int cellX = CanvasLayout.toggleColumnX(0, inner, columns, column);
                    int cellWidth = CanvasLayout.toggleCellWidth(inner, columns, column);
                    assertEquals(column == 0 ? 0 : previousRight + CanvasLayout.TOGGLE_COLUMN_GAP, cellX, "column " + column + " starts wrongly at " + where);
                    if (columns == 2) {
                        assertTrue(cellWidth >= CanvasLayout.toggleWidthShowing(widestLabel), "column " + column + " cuts its label at " + where);
                    }
                    previousRight = cellX + cellWidth;
                }
                assertEquals(inner, previousRight, "the toggles stop short of the row's right edge at " + where);
            }
        }
    }

    @Test
    void textIsScaledOnlyFromGuiScaleThreeAndAlwaysByWholeScreenPixelsPerFontPixel() {
        assertEquals(1.0F, CanvasLayout.textScale(1));
        assertEquals(1.0F, CanvasLayout.textScale(2));
        assertEquals(0.75F, CanvasLayout.textScale(4));
        for (int guiScale = 3; guiScale <= 8; guiScale++) {
            assertEquals(guiScale - 1, guiScale * CanvasLayout.textScale(guiScale), 0.0001F, "font pixels are not whole screen pixels at GUI scale " + guiScale);
        }
        assertEquals(6, CanvasLayout.scaledLineHeight(CanvasLayout.textScale(3)));
        assertEquals(7, CanvasLayout.scaledLineHeight(CanvasLayout.textScale(4)));
        assertEquals(9, CanvasLayout.scaledLineHeight(UNSCALED));
        assertEquals(20, CanvasLayout.choiceOptionHeight(CanvasLayout.scaledLineHeight(UNSCALED)));
        assertEquals(17, CanvasLayout.choiceOptionHeight(CanvasLayout.scaledLineHeight(CanvasLayout.textScale(3))));
        assertEquals(22, CanvasLayout.choiceBoxHeadingHeight(CanvasLayout.scaledLineHeight(UNSCALED), 1));
        assertEquals(16, CanvasLayout.choiceBoxHeadingHeight(CanvasLayout.scaledLineHeight(CanvasLayout.textScale(3)), 1));
        assertEquals(22, CanvasLayout.choiceBoxHeadingHeight(CanvasLayout.scaledLineHeight(CanvasLayout.textScale(3)), 2));
    }

    @Test
    void everyCategoryBoxHoldsOnlyItsOptionsAndTheHeadingSitsAboveIt() {
        int twoThirdsLine = CanvasLayout.scaledLineHeight(CanvasLayout.textScale(3));
        assertEquals(130, CanvasLayout.choiceBoxHeight(6, twoThirdsLine));
        assertEquals(67, CanvasLayout.choiceBoxHeight(3, twoThirdsLine));
        assertEquals(148, CanvasLayout.choiceBoxHeight(6, CanvasLayout.scaledLineHeight(UNSCALED)));
        for (int lineHeight = 6; lineHeight <= 9; lineHeight++) {
            for (int options = 1; options <= 7; options++) {
                int box = CanvasLayout.choiceBoxHeight(options, lineHeight);
                int content = options * CanvasLayout.choiceOptionHeight(lineHeight) + (options - 1) * CanvasLayout.CHOICE_OPTION_GAP;
                assertEquals(content + 2 * CanvasLayout.CHOICE_BOX_PADDING, box);
                assertTrue(CanvasLayout.choiceBoxHeight(options + 1, lineHeight) > box);
            }
        }
    }

    @Test
    void aChoiceBoxShowsAtMostSixOptionsAndScrollsThroughTheRest() {
        assertEquals(6, CanvasLayout.MAX_VISIBLE_CHOICE_OPTIONS);
        assertEquals(4, CanvasLayout.visibleChoiceOptions(4));
        assertEquals(6, CanvasLayout.visibleChoiceOptions(6));
        assertEquals(6, CanvasLayout.visibleChoiceOptions(9));
        assertEquals(0, CanvasLayout.clampFirstVisibleChoice(-3, 9));
        assertEquals(3, CanvasLayout.clampFirstVisibleChoice(8, 9));
        assertEquals(0, CanvasLayout.clampFirstVisibleChoice(2, 5));
        assertEquals(0, CanvasLayout.clampFirstVisibleChoice(2, 6));
        for (int options = 7; options <= 12; options++) {
            for (int selected = 0; selected < options; selected++) {
                int first = CanvasLayout.firstVisibleChoiceShowing(selected, options);
                assertTrue(first <= selected && selected < first + CanvasLayout.MAX_VISIBLE_CHOICE_OPTIONS,
                        "option " + selected + " of " + options + " is not inside the window starting at " + first);
                assertTrue(first >= 0 && first <= options - CanvasLayout.MAX_VISIBLE_CHOICE_OPTIONS);
            }
        }
        assertEquals(0, CanvasLayout.firstVisibleChoiceShowing(5, 9));
        assertEquals(1, CanvasLayout.firstVisibleChoiceShowing(6, 9));
        assertEquals(3, CanvasLayout.firstVisibleChoiceShowing(8, 9));
    }

    @Test
    void theChoiceScrollbarThumbSpansTheTrackAtTheEndsAndFollowsTheMouse() {
        for (int trackHeight = 90; trackHeight <= 140; trackHeight += 5) {
            for (int options = 7; options <= 12; options++) {
                int hidden = options - CanvasLayout.MAX_VISIBLE_CHOICE_OPTIONS;
                int thumb = CanvasLayout.choiceThumbHeight(trackHeight, options);
                assertTrue(thumb >= CanvasLayout.CHOICE_SCROLLBAR_MIN_THUMB && thumb < trackHeight);
                assertEquals(40, CanvasLayout.choiceThumbTop(40, trackHeight, 0, options));
                assertEquals(40 + trackHeight, CanvasLayout.choiceThumbTop(40, trackHeight, hidden, options) + thumb);
                for (int first = 0; first <= hidden; first++) {
                    int top = CanvasLayout.choiceThumbTop(40, trackHeight, first, options);
                    assertEquals(first, CanvasLayout.firstVisibleChoiceForThumbCentre(top + thumb / 2.0D, 40, trackHeight, options),
                            "dragging to the thumb's own position changed the window for " + options + " options on a " + trackHeight + " track");
                }
                assertEquals(0, CanvasLayout.firstVisibleChoiceForThumbCentre(-500, 40, trackHeight, options));
                assertEquals(hidden, CanvasLayout.firstVisibleChoiceForThumbCentre(5000, 40, trackHeight, options));
            }
        }
        assertEquals(0, CanvasLayout.firstVisibleChoiceForThumbCentre(70, 40, 100, 6));
    }

    @Test
    void everyChoiceColumnKeepsItsMinimumWidthOnEverySupportedCanvas() {
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width++) {
            int inner = CanvasLayout.cluster(width, 360, ContentKind.BEHAVIOR).cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
            int unscaledColumns = CanvasLayout.choiceColumns(inner, UNSCALED);
            for (int guiScale = 1; guiScale <= 5; guiScale++) {
                float textScale = CanvasLayout.textScale(guiScale);
                int columns = CanvasLayout.choiceColumns(inner, textScale);
                int columnWidth = CanvasLayout.choiceColumnWidth(inner, columns);
                int minimum = CanvasLayout.choiceColumnMinWidth(columns, textScale);
                assertTrue(columnWidth >= minimum, columns + " columns at width " + width + ", GUI scale " + guiScale + " are only " + columnWidth + " wide");
                assertTrue(columns * columnWidth + (columns - 1) * CanvasLayout.CHOICE_COLUMN_GAP <= inner,
                        "the columns overflow at width " + width + ", GUI scale " + guiScale);
                assertTrue(columns >= unscaledColumns, "smaller text gave fewer columns at width " + width + ", GUI scale " + guiScale);
            }
        }
    }

    @Test
    void chipsShareTheirRowWithoutOverflowingOrGrowingPastTheirText() {
        assertArrayEquals(new int[] {60, 70, 70}, CanvasLayout.shareWidths(new int[] {60, 120, 125}, 200));
        assertArrayEquals(new int[] {60, 120, 125}, CanvasLayout.shareWidths(new int[] {60, 120, 125}, 400));
        assertArrayEquals(new int[] {0, 0}, CanvasLayout.shareWidths(new int[] {40, 50}, 0));
        assertArrayEquals(new int[0], CanvasLayout.shareWidths(new int[0], 100));
        for (int budget = 0; budget <= 400; budget++) {
            int[] natural = {35, 90, 140, 61};
            int[] widths = CanvasLayout.shareWidths(natural, budget);
            int total = 0;
            for (int i = 0; i < natural.length; i++) {
                assertTrue(widths[i] >= 0 && widths[i] <= natural[i], "chip " + i + " has width " + widths[i] + " of " + natural[i] + " at budget " + budget);
                total += widths[i];
            }
            assertTrue(total <= budget, "chips take " + total + " of " + budget);
        }
    }

    @Test
    void theHintPanelLeavesRoomToScrollOnEverySupportedCanvas() {
        for (int width = SMALLEST_WIDTH; width <= LARGEST_WIDTH; width += 7) {
            for (int height = SMALLEST_HEIGHT; height <= LARGEST_HEIGHT; height += 9) {
                Cluster cluster = CanvasLayout.cluster(width, height, ContentKind.BEHAVIOR);
                int cardHeight = cluster.panelBottom() - cluster.panelTop();
                boolean compact = CanvasLayout.compactHintPanel(cardHeight);
                for (int guiScale = 1; guiScale <= 5; guiScale++) {
                    float textScale = CanvasLayout.textScale(guiScale);
                    int lineHeight = CanvasLayout.scaledLineHeight(textScale);
                    int panelHeight = CanvasLayout.hintPanelHeight(compact, lineHeight, CanvasLayout.hintBodyLines(compact, textScale));
                    int viewport = cardHeight - 2 * CanvasLayout.CARD_INNER_PADDING - panelHeight - CanvasLayout.HINT_PANEL_GAP;
                    assertTrue(viewport >= 80, "only " + viewport + " px left to scroll at " + width + "x" + height + ", GUI scale " + guiScale);
                }
            }
        }
    }

    @Test
    void theReferenceCardKeepsTheFullHintPanelAndItsPreview() {
        Cluster reference = CanvasLayout.cluster(640, 360, ContentKind.BEHAVIOR);
        int cardHeight = reference.panelBottom() - reference.panelTop();
        assertFalse(CanvasLayout.compactHintPanel(cardHeight));
        int panelWidth = reference.cardWidth() - 2 * CanvasLayout.CARD_INNER_PADDING;
        float twoThirds = CanvasLayout.textScale(3);
        int unscaledHeight = CanvasLayout.hintPanelHeight(false, 9, CanvasLayout.hintBodyLines(false, UNSCALED));
        int scaledHeight = CanvasLayout.hintPanelHeight(false, 6, CanvasLayout.hintBodyLines(false, twoThirds));
        assertEquals(79, unscaledHeight);
        assertEquals(64, scaledHeight);
        assertEquals(56, CanvasLayout.hintPreviewSize(panelWidth, false, unscaledHeight));
        assertEquals(48, CanvasLayout.hintPreviewSize(panelWidth, false, scaledHeight));
        assertEquals(0, CanvasLayout.hintPreviewSize(panelWidth, true, 37));
        assertEquals(0, CanvasLayout.hintPreviewSize(CanvasLayout.HINT_PREVIEW_MIN_PANEL_WIDTH - 1, false, unscaledHeight));
        assertEquals(4, CanvasLayout.hintBodyLines(false, UNSCALED));
        assertEquals(3, CanvasLayout.hintBodyLines(true, UNSCALED));
        assertEquals(3, CanvasLayout.hintBodyLines(false, twoThirds));
        assertEquals(2, CanvasLayout.hintBodyLines(true, twoThirds));
        assertEquals(3, CanvasLayout.hintBodyLines(true, CanvasLayout.textScale(4)));
        assertEquals(55, CanvasLayout.hintPanelHeight(true, 9, 3));
        assertEquals(37, CanvasLayout.hintPanelHeight(true, 6, 2));
        assertTrue(CanvasLayout.compactHintPanel(CanvasLayout.HINT_PANEL_COMPACT_BELOW_CARD_HEIGHT - 1));
        assertFalse(CanvasLayout.compactHintPanel(CanvasLayout.HINT_PANEL_COMPACT_BELOW_CARD_HEIGHT));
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

    @Test
    void theRailFitsEveryTabAtTheSmallestSupportedCanvas() {
        int tabs = 7;
        int railHeight = tabs * CanvasLayout.NAV_ROW_HEIGHT + (tabs - 1) * CanvasLayout.NAV_ROW_GAP;
        for (ContentKind kind : ContentKind.values()) {
            CanvasLayout.Cluster cluster = CanvasLayout.cluster(SMALLEST_WIDTH, SMALLEST_HEIGHT, kind);
            assertTrue(railHeight <= cluster.panelBottom() - cluster.panelTop(), kind + " panel is shorter than the " + tabs + "-tab rail");
        }
    }
}
