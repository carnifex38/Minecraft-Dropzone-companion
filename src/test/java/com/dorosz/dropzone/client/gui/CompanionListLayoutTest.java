package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.client.gui.CompanionListLayout.Frame;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionListLayoutTest {
    private static final int[] WIDTHS = {320, 360, 400, 427, 480, 640, 854, 960, 1280, 1600};
    private static final int[] HEIGHTS = {240, 270, 300, 360, 480, 540, 720, 1080};

    @Test
    void theReferenceCanvasGetsTheWideTwoColumnWindowAtItsFullHeight() {
        Frame frame = CompanionListLayout.compute(640, 360, false, 1);
        assertFalse(frame.compact());
        assertEquals(CompanionListLayout.WIDE_DESIRED_WIDTH, frame.panel().width());
        assertEquals(CompanionListLayout.WIDE_BODY_MAX_HEIGHT, frame.roster().height());
        assertEquals(frame.roster().right() + CompanionListLayout.COLUMN_GAP, frame.detail().left());
        assertTrue(frame.content().height() > CompanionListLayout.PREVIEW_MIN_HEIGHT);
    }

    @Test
    void theSmallestSupportedCanvasUsesTheCompactWindowAndShowsEverythingWithoutScrolling() {
        Frame frame = CompanionListLayout.compute(320, 240, false, 1);
        assertTrue(frame.compact());
        assertNull(frame.detail());
        assertTrue(frame.contentViewportHeight() >= frame.content().height(), "the info card and the four buttons fit unscrolled");
    }

    @Test
    void aShortButWideCanvasKeepsTheTwoColumnsWithAShrunkenModelBox() {
        Frame frame = CompanionListLayout.compute(427, 240, false, 1);
        assertFalse(frame.compact());
        assertTrue(frame.content().height() >= CompanionListLayout.PREVIEW_MIN_HEIGHT);
        assertTrue(frame.content().height() < 100);
    }

    @Test
    void theFormationGridAlwaysFitsItsBox() {
        for (int width : WIDTHS) {
            for (int height : HEIGHTS) {
                Frame frame = CompanionListLayout.compute(width, height, true, 1);
                assertTrue(frame.content().width() >= CompanionListLayout.GRID_SIZE, width + "x" + height + " grid width");
                if (!frame.compact()) {
                    assertTrue(frame.content().height() >= CompanionListLayout.GRID_SIZE, width + "x" + height + " grid height");
                }
            }
        }
    }

    @Test
    void everyCanvasKeepsThePanelInsideTheScreenAndTheColumnsInsideThePanel() {
        for (int width : WIDTHS) {
            for (int height : HEIGHTS) {
                for (boolean formation : new boolean[] {false, true}) {
                    for (int lines : new int[] {1, 2}) {
                        String where = width + "x" + height + (formation ? " formation " : " main ") + lines + " line(s)";
                        Frame frame = CompanionListLayout.compute(width, height, formation, lines);
                        assertTrue(frame.panel().left() >= 0 && frame.panel().right() <= width, where + " panel horizontally");
                        assertTrue(frame.panel().top() >= 0 && frame.panel().bottom() <= height, where + " panel vertically");
                        assertNotNull(frame.roster(), where);
                        assertTrue(frame.roster().left() >= frame.panel().left() && frame.roster().right() <= frame.panel().right(), where + " roster inside");
                        assertTrue(frame.footerY() + CompanionListLayout.BUTTON_HEIGHT <= frame.panel().bottom(), where + " footer inside");
                        if (frame.compact()) {
                            assertNull(frame.detail(), where);
                        } else {
                            assertTrue(frame.detail().right() <= frame.panel().right(), where + " detail inside");
                            assertTrue(frame.detail().width() - 2 * CompanionListLayout.DETAIL_PADDING >= CompanionListLayout.GRID_SIZE, where + " detail wide enough for the grid");
                            assertTrue(frame.detail().bottom() <= frame.footerY(), where + " detail above the footer");
                        }
                    }
                }
            }
        }
    }

    @Test
    void aCanvasTooShortForTheModelBoxOrTheGridFallsBackToTheCompactWindow() {
        assertTrue(CompanionListLayout.compute(427, 200, false, 1).compact(), "main view at 427x200");
        assertTrue(CompanionListLayout.compute(427, 210, true, 1).compact(), "formation view at 427x210");
        assertFalse(CompanionListLayout.compute(427, 240, true, 1).compact(), "formation view at 427x240 still fits two columns");
    }

    @Test
    void aSecondSubtitleLineMakesThePanelExactlyOneLineTallerWhenThereIsRoom() {
        Frame one = CompanionListLayout.compute(640, 360, true, 1);
        Frame two = CompanionListLayout.compute(640, 360, true, 2);
        assertEquals(CompanionListLayout.SUBTITLE_LINE, CompanionListLayout.titleBlock(2) - CompanionListLayout.titleBlock(1));
        assertEquals(CompanionListLayout.SUBTITLE_LINE, two.panel().height() - one.panel().height());
    }
}
