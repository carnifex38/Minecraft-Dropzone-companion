package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.client.gui.SparringBellLayout.Frame;
import com.dorosz.dropzone.client.gui.SparringBellLayout.Rect;
import com.dorosz.dropzone.sparring.SparringRules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringBellLayoutTest {
    private static final int[][] CANVASES = {
            {320, 240}, {427, 240}, {480, 270}, {640, 360}, {854, 480}, {960, 540}, {1920, 1080}
    };
    private static final int NARROWEST_USABLE_SLOT = 70;
    private static final int LOWEST_USABLE_SLOT = 22;
    private static final int FEWEST_ROSTER_CELLS = 3;
    private static final int NARROWEST_USABLE_ROSTER_CELL = 80;
    private static final int SMALLEST_USABLE_RING = 80;

    private static boolean inside(Rect outer, Rect inner) {
        return inner.left() >= outer.left() && inner.top() >= outer.top() && inner.right() <= outer.right() && inner.bottom() <= outer.bottom();
    }

    private static boolean overlap(Rect first, Rect second) {
        return first.left() < second.right() && second.left() < first.right() && first.top() < second.bottom() && second.top() < first.bottom();
    }

    private static List<Rect> everyPart(Frame frame) {
        List<Rect> parts = new ArrayList<>();
        parts.add(frame.title());
        parts.add(frame.status());
        parts.add(frame.redHeader());
        parts.add(frame.blueHeader());
        parts.addAll(frame.redSlots());
        parts.addAll(frame.blueSlots());
        parts.add(frame.mapTitle());
        parts.add(frame.mapStatus());
        parts.add(frame.ring());
        parts.add(frame.rosterLabel());
        parts.addAll(frame.rosterCells());
        parts.add(frame.arenaShapeButton());
        parts.add(frame.arenaSizeButton());
        parts.add(frame.showArenaButton());
        parts.add(frame.moveArenaButton());
        parts.add(frame.talentsButton());
        parts.add(frame.sizeButton());
        parts.add(frame.matchButton());
        parts.add(frame.restoreButton());
        parts.add(frame.ringButton());
        parts.add(frame.doneButton());
        return parts;
    }

    @Test
    void everyPartStaysInsideThePanelAndNoTwoPartsOverlapOnAnyCanvas() {
        for (int[] canvas : CANVASES) {
            for (int teamSize = SparringRules.MIN_TEAM_SIZE; teamSize <= SparringRules.MAX_TEAM_SIZE; teamSize++) {
                Frame frame = SparringBellLayout.of(canvas[0], canvas[1], teamSize);
                String where = canvas[0] + "x" + canvas[1] + " with teams of " + teamSize;
                assertTrue(inside(new Rect(0, 0, canvas[0], canvas[1]), frame.panel()), "panel on " + where);
                List<Rect> parts = everyPart(frame);
                for (int first = 0; first < parts.size(); first++) {
                    assertTrue(inside(frame.panel(), parts.get(first)), parts.get(first) + " inside the panel on " + where);
                    for (int second = first + 1; second < parts.size(); second++) {
                        assertFalse(overlap(parts.get(first), parts.get(second)), parts.get(first) + " and " + parts.get(second) + " on " + where);
                    }
                }
            }
        }
    }

    @Test
    void everySideShowsOneSlotPerFighterAndTheSlotsStayUsableOnTheSmallestCanvas() {
        for (int[] canvas : CANVASES) {
            for (int teamSize = SparringRules.MIN_TEAM_SIZE; teamSize <= SparringRules.MAX_TEAM_SIZE; teamSize++) {
                Frame frame = SparringBellLayout.of(canvas[0], canvas[1], teamSize);
                assertEquals(teamSize, frame.redSlots().size());
                assertEquals(teamSize, frame.blueSlots().size());
                for (int side = 0; side < SparringRules.TEAM_SIDES; side++) {
                    for (Rect slot : frame.slots(side)) {
                        assertTrue(slot.width() >= NARROWEST_USABLE_SLOT, "slot width " + slot.width() + " on " + canvas[0] + "x" + canvas[1]);
                        assertTrue(slot.height() >= LOWEST_USABLE_SLOT, "slot height " + slot.height() + " on " + canvas[0] + "x" + canvas[1]);
                    }
                }
                assertTrue(frame.ring().width() >= SMALLEST_USABLE_RING, "ring size " + frame.ring().width());
                assertEquals(frame.ring().width(), frame.ring().height());
                assertTrue(frame.rosterCells().size() >= FEWEST_ROSTER_CELLS, "roster cells " + frame.rosterCells().size());
                assertTrue(frame.rosterCells().get(0).width() >= NARROWEST_USABLE_ROSTER_CELL, "roster cell width " + frame.rosterCells().get(0).width());
                assertTrue(inside(frame.map(), frame.ring()) && inside(frame.map(), frame.mapTitle()) && inside(frame.map(), frame.mapStatus()),
                        "the map card holds its heading and ring on " + canvas[0] + "x" + canvas[1]);
                for (int side = 0; side < SparringRules.TEAM_SIDES; side++) {
                    for (Rect slot : frame.slots(side)) {
                        assertFalse(overlap(slot, frame.map()), "a slot and the map card on " + canvas[0] + "x" + canvas[1]);
                    }
                }
            }
        }
    }

    @Test
    void theRedSideIsLeftOfTheRingAndTheBlueSideRightOfIt() {
        Frame frame = SparringBellLayout.of(640, 360, 3);
        assertTrue(frame.redSlots().get(0).right() <= frame.ring().left());
        assertTrue(frame.blueSlots().get(0).left() >= frame.ring().right());
    }

    @Test
    void theRingIsTurnedByQuarterTurnsUntilTheRedPadsAreOnTheLeft() {
        int[][] fromRedToBlue = {{6, 0}, {-6, 0}, {0, 6}, {0, -6}, {5, 4}, {-4, -5}, {-3, 7}};
        for (int[] direction : fromRedToBlue) {
            int turns = SparringBellLayout.quarterTurnsPuttingRedOnTheLeft(direction[0], direction[1]);
            SparringBellLayout.RingOffset blueSeenFromRed = SparringBellLayout.turned(direction[0], direction[1], turns);
            assertTrue(blueSeenFromRed.right() > 0 && blueSeenFromRed.right() >= Math.abs(blueSeenFromRed.down()),
                    "blue is drawn to the right of red for " + direction[0] + ", " + direction[1] + " but lands at " + blueSeenFromRed);
        }
        assertEquals(0, SparringBellLayout.quarterTurnsPuttingRedOnTheLeft(6, 0));
        assertEquals(2, SparringBellLayout.quarterTurnsPuttingRedOnTheLeft(-6, 0));
        assertEquals(0, SparringBellLayout.quarterTurnsPuttingRedOnTheLeft(0, 0));
    }

    @Test
    void turningTheRingKeepsDistancesAndNeverMirrorsIt() {
        for (int turns = 0; turns < 4; turns++) {
            SparringBellLayout.RingOffset east = SparringBellLayout.turned(3, 0, turns);
            SparringBellLayout.RingOffset south = SparringBellLayout.turned(0, 3, turns);
            assertEquals(9, east.right() * east.right() + east.down() * east.down());
            assertEquals(9, east.right() * south.down() - east.down() * south.right(), "south stays clockwise of east after " + turns + " turns");
        }
        assertEquals(SparringBellLayout.turned(2, 5, 1), SparringBellLayout.turned(2, 5, 5));
    }

    @Test
    void aPadAtTheEdgeOfTheRadiusIsDrawnInsideTheRing() {
        int ringSize = 120;
        int marker = 9;
        for (int arenaSize : new int[] {4, 8, SparringRules.BELL_RADIUS}) {
            int offset = SparringBellLayout.padCentreOffset(arenaSize, arenaSize, ringSize, marker);
            assertTrue(offset + marker / 2 + 1 <= ringSize / 2, "offset " + offset);
            assertTrue(offset >= ringSize / 2 - marker, "a pad on the edge of the arena is drawn at the edge of the view, offset " + offset);
            assertEquals(-offset, SparringBellLayout.padCentreOffset(-arenaSize, arenaSize, ringSize, marker));
            assertEquals(0, SparringBellLayout.padCentreOffset(0, arenaSize, ringSize, marker));
        }
    }

    @Test
    void theRosterScrollsOnlyAsFarAsItsLastCompanion() {
        assertEquals(0, SparringBellLayout.firstRosterIndexShowing(5, 4, 10));
        assertEquals(2, SparringBellLayout.firstRosterIndexShowing(5, 12, 10));
        assertEquals(0, SparringBellLayout.firstRosterIndexShowing(-1, 12, 10));
    }
}
