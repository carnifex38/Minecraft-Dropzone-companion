package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.sparring.SparringRules;

final class SparringBellLayout {
    private SparringBellLayout() {}

    static final int DESIRED_WIDTH = 460;
    static final int DESIRED_HEIGHT = 310;
    static final int PADDING = 8;
    static final int GAP = 4;
    static final int TEXT_LINE = 10;
    static final int BUTTON_HEIGHT = 20;
    static final int ROSTER_CELL_HEIGHT = 24;
    static final int ROSTER_CELL_WIDTH = 88;
    static final int MAX_SLOT_HEIGHT = 50;
    static final int MAX_RING_SIZE = 150;
    static final int FACE_SIZE = 16;
    static final int LARGE_FACE_SIZE = 32;
    static final int MAP_PADDING = 4;
    static final int SMALLEST_RING_UNDER_A_HEADING = 96;

    record Rect(int left, int top, int width, int height) {
        int right() {
            return this.left + this.width;
        }

        int bottom() {
            return this.top + this.height;
        }

        boolean contains(double x, double y) {
            return x >= this.left && x < this.right() && y >= this.top && y < this.bottom();
        }
    }

    record Frame(
            Rect panel,
            Rect title,
            Rect status,
            Rect redHeader,
            Rect blueHeader,
            List<Rect> redSlots,
            List<Rect> blueSlots,
            Rect map,
            Rect mapTitle,
            Rect mapStatus,
            Rect ring,
            Rect rosterLabel,
            List<Rect> rosterCells,
            Rect arenaShapeButton,
            Rect arenaSizeButton,
            Rect showArenaButton,
            Rect moveArenaButton,
            Rect talentsButton,
            Rect sizeButton,
            Rect matchButton,
            Rect restoreButton,
            Rect ringButton,
            Rect doneButton) {
        List<Rect> slots(int side) {
            return side == SparringRules.RED ? this.redSlots : this.blueSlots;
        }
    }

    static Frame of(int canvasWidth, int canvasHeight, int teamSize) {
        int size = SparringRules.clampTeamSize(teamSize);
        CanvasLayout.Panel dialog = CanvasLayout.dialog(canvasWidth, canvasHeight, DESIRED_WIDTH, DESIRED_HEIGHT);
        Rect panel = new Rect(dialog.left(), dialog.top(), dialog.width(), dialog.height());
        int left = panel.left() + PADDING;
        int width = panel.width() - 2 * PADDING;

        Rect title = new Rect(left, panel.top() + PADDING, width, TEXT_LINE);
        Rect status = new Rect(left, title.bottom(), width, TEXT_LINE);
        int buttonsTop = panel.bottom() - PADDING - BUTTON_HEIGHT;
        int arenaRowTop = buttonsTop - GAP - BUTTON_HEIGHT;
        int rosterTop = arenaRowTop - GAP - ROSTER_CELL_HEIGHT;
        Rect rosterLabel = new Rect(left, rosterTop - TEXT_LINE, width, TEXT_LINE);
        int middleTop = status.bottom() + GAP;
        int middleHeight = Math.max(0, rosterLabel.top() - GAP - middleTop);

        int widestRing = Math.min(MAX_RING_SIZE, width * 2 / 5 - 2 * MAP_PADDING);
        int headingHeight = 2 * TEXT_LINE + GAP;
        boolean heading = Math.min(widestRing, middleHeight - 2 * MAP_PADDING - headingHeight) >= SMALLEST_RING_UNDER_A_HEADING;
        int roomForTheRing = middleHeight - 2 * MAP_PADDING - (heading ? headingHeight : 0);
        int ringSize = Math.max(0, Math.min(roomForTheRing, widestRing));
        int mapWidth = ringSize + 2 * MAP_PADDING;
        int columnWidth = Math.max(0, (width - mapWidth - 2 * GAP) / 2);
        Rect map = new Rect(left + columnWidth + GAP + (width - 2 * columnWidth - 2 * GAP - mapWidth) / 2, middleTop, mapWidth, middleHeight);
        int mapLeft = map.left() + MAP_PADDING;
        Rect mapTitle = new Rect(mapLeft, map.top() + MAP_PADDING, ringSize, heading ? TEXT_LINE : 0);
        Rect mapStatus = new Rect(mapLeft, mapTitle.bottom(), ringSize, heading ? TEXT_LINE : 0);
        int ringAreaTop = mapStatus.bottom() + (heading ? GAP : 0);
        Rect ring = new Rect(mapLeft, ringAreaTop + (map.bottom() - MAP_PADDING - ringAreaTop - ringSize) / 2, ringSize, ringSize);
        int blueLeft = left + width - columnWidth;
        Rect redHeader = new Rect(left, middleTop, columnWidth, TEXT_LINE);
        Rect blueHeader = new Rect(blueLeft, middleTop, columnWidth, TEXT_LINE);
        int slotsTop = middleTop + TEXT_LINE + GAP;
        int slotHeight = Math.max(0, Math.min(MAX_SLOT_HEIGHT, (rosterLabel.top() - GAP - slotsTop - GAP * (size - 1)) / size));
        List<Rect> redSlots = new ArrayList<>(size);
        List<Rect> blueSlots = new ArrayList<>(size);
        for (int slot = 0; slot < size; slot++) {
            int top = slotsTop + slot * (slotHeight + GAP);
            redSlots.add(new Rect(left, top, columnWidth, slotHeight));
            blueSlots.add(new Rect(blueLeft, top, columnWidth, slotHeight));
        }

        int cellCount = Math.max(1, (width + GAP) / (ROSTER_CELL_WIDTH + GAP));
        int cellWidth = Math.max(0, (width - GAP * (cellCount - 1)) / cellCount);
        List<Rect> rosterCells = new ArrayList<>(cellCount);
        for (int cell = 0; cell < cellCount; cell++) {
            rosterCells.add(new Rect(left + cell * (cellWidth + GAP), rosterTop, cellWidth, ROSTER_CELL_HEIGHT));
        }

        int arenaButtonWidth = (width - 4 * GAP) / 5;
        Rect arenaShapeButton = new Rect(left, arenaRowTop, arenaButtonWidth, BUTTON_HEIGHT);
        Rect arenaSizeButton = new Rect(arenaShapeButton.right() + GAP, arenaRowTop, arenaButtonWidth, BUTTON_HEIGHT);
        Rect showArenaButton = new Rect(arenaSizeButton.right() + GAP, arenaRowTop, arenaButtonWidth, BUTTON_HEIGHT);
        Rect moveArenaButton = new Rect(showArenaButton.right() + GAP, arenaRowTop, arenaButtonWidth, BUTTON_HEIGHT);
        Rect talentsButton = new Rect(moveArenaButton.right() + GAP, arenaRowTop, left + width - moveArenaButton.right() - GAP, BUTTON_HEIGHT);

        int usable = width - 4 * GAP;
        int sizeWidth = usable * 16 / 100;
        int matchWidth = usable * 26 / 100;
        int restoreWidth = usable * 25 / 100;
        int ringWidth = usable * 20 / 100;
        int doneWidth = usable - sizeWidth - matchWidth - restoreWidth - ringWidth;
        Rect sizeButton = new Rect(left, buttonsTop, sizeWidth, BUTTON_HEIGHT);
        Rect matchButton = new Rect(sizeButton.right() + GAP, buttonsTop, matchWidth, BUTTON_HEIGHT);
        Rect restoreButton = new Rect(matchButton.right() + GAP, buttonsTop, restoreWidth, BUTTON_HEIGHT);
        Rect ringButton = new Rect(restoreButton.right() + GAP, buttonsTop, ringWidth, BUTTON_HEIGHT);
        Rect doneButton = new Rect(ringButton.right() + GAP, buttonsTop, doneWidth, BUTTON_HEIGHT);

        return new Frame(panel, title, status, redHeader, blueHeader, List.copyOf(redSlots), List.copyOf(blueSlots), map, mapTitle, mapStatus, ring,
                rosterLabel, List.copyOf(rosterCells), arenaShapeButton, arenaSizeButton, showArenaButton, moveArenaButton, talentsButton, sizeButton, matchButton, restoreButton, ringButton, doneButton);
    }

    static int firstRosterIndexShowing(int requestedFirst, int rosterSize, int cellCount) {
        return Math.max(0, Math.min(requestedFirst, rosterSize - cellCount));
    }

    record RingOffset(int right, int down) {}

    static int quarterTurnsPuttingRedOnTheLeft(double fromRedToBlueEast, double fromRedToBlueSouth) {
        double[] rightwardAfterTurns = {fromRedToBlueEast, fromRedToBlueSouth, -fromRedToBlueEast, -fromRedToBlueSouth};
        int best = 0;
        for (int turns = 1; turns < rightwardAfterTurns.length; turns++) {
            if (rightwardAfterTurns[turns] > rightwardAfterTurns[best]) {
                best = turns;
            }
        }
        return best;
    }

    static RingOffset turned(int east, int south, int quarterTurns) {
        return switch (Math.floorMod(quarterTurns, 4)) {
            case 1 -> new RingOffset(south, -east);
            case 2 -> new RingOffset(-east, -south);
            case 3 -> new RingOffset(-south, east);
            default -> new RingOffset(east, south);
        };
    }

    static int padCentreOffset(int blocksFromTheBell, int arenaSize, int ringSize, int padMarkerSize) {
        double reach = (ringSize - padMarkerSize) / 2.0D - 1.0D;
        int offset = (int) Math.round(Math.abs(blocksFromTheBell) * reach / Math.max(1, arenaSize));
        return blocksFromTheBell < 0 ? -offset : offset;
    }
}
