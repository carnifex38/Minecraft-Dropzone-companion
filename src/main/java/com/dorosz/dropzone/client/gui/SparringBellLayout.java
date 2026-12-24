package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.sparring.SparringRules;

final class SparringBellLayout {
    private SparringBellLayout() {}

    static final int DESIRED_WIDTH = 580;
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
    static final int NARROWEST_SETTINGS = 78;
    static final int WIDEST_SETTINGS = 120;
    static final int SETTINGS_SHARE_PERCENT = 22;
    static final int SETTINGS_PADDING = 4;
    static final int OPTION_ROWS_A_SECTION = 4;
    static final int MATCH_RULE_ROWS = 5;
    static final int OPTION_ROW_SPACING = 2;
    static final int HIGHEST_OPTION_ROW = 18;
    static final int RING_BUTTON_HEIGHT = 24;
    static final int DONE_BUTTON_HEIGHT = 18;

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
            Rect settings,
            Rect arenaHeading,
            Rect rulesHeading,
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
            Rect spectatorsButton,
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
        int inner = panel.width() - 2 * PADDING;
        int settingsWidth = Math.max(NARROWEST_SETTINGS, Math.min(WIDEST_SETTINGS, inner * SETTINGS_SHARE_PERCENT / 100));
        Rect settings = new Rect(panel.left() + PADDING, panel.top() + PADDING, settingsWidth, panel.height() - 2 * PADDING);
        int left = settings.right() + PADDING;
        int width = panel.right() - PADDING - left;

        Rect title = new Rect(left, panel.top() + PADDING, width, TEXT_LINE);
        Rect status = new Rect(left, title.bottom(), width, TEXT_LINE);
        int rosterTop = panel.bottom() - PADDING - ROSTER_CELL_HEIGHT;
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

        int optionLeft = settings.left() + SETTINGS_PADDING;
        int optionWidth = settings.width() - 2 * SETTINGS_PADDING;
        int optionsTop = settings.top() + SETTINGS_PADDING;
        int optionsBottom = settings.bottom() - SETTINGS_PADDING;
        Rect doneButton = new Rect(optionLeft, optionsBottom - DONE_BUTTON_HEIGHT, optionWidth, DONE_BUTTON_HEIGHT);
        Rect ringButton = new Rect(optionLeft, doneButton.top() - GAP - RING_BUTTON_HEIGHT, optionWidth, RING_BUTTON_HEIGHT);
        int roomForOptionRows = ringButton.top() - GAP - optionsTop - 2 * TEXT_LINE - GAP;
        int optionRowPitch = Math.max(OPTION_ROW_SPACING, Math.min(HIGHEST_OPTION_ROW + OPTION_ROW_SPACING, roomForOptionRows / (OPTION_ROWS_A_SECTION + MATCH_RULE_ROWS)));
        int optionRowHeight = optionRowPitch - OPTION_ROW_SPACING;
        Rect arenaHeading = new Rect(optionLeft, optionsTop, optionWidth, TEXT_LINE);
        int arenaRowsTop = arenaHeading.bottom();
        Rect arenaShapeButton = new Rect(optionLeft, arenaRowsTop, optionWidth, optionRowHeight);
        Rect arenaSizeButton = new Rect(optionLeft, arenaRowsTop + optionRowPitch, optionWidth, optionRowHeight);
        Rect showArenaButton = new Rect(optionLeft, arenaRowsTop + 2 * optionRowPitch, optionWidth, optionRowHeight);
        Rect moveArenaButton = new Rect(optionLeft, arenaRowsTop + 3 * optionRowPitch, optionWidth, optionRowHeight);
        Rect rulesHeading = new Rect(optionLeft, arenaRowsTop + OPTION_ROWS_A_SECTION * optionRowPitch + GAP, optionWidth, TEXT_LINE);
        int rulesRowsTop = rulesHeading.bottom();
        Rect sizeButton = new Rect(optionLeft, rulesRowsTop, optionWidth, optionRowHeight);
        Rect matchButton = new Rect(optionLeft, rulesRowsTop + optionRowPitch, optionWidth, optionRowHeight);
        Rect talentsButton = new Rect(optionLeft, rulesRowsTop + 2 * optionRowPitch, optionWidth, optionRowHeight);
        Rect restoreButton = new Rect(optionLeft, rulesRowsTop + 3 * optionRowPitch, optionWidth, optionRowHeight);
        Rect spectatorsButton = new Rect(optionLeft, rulesRowsTop + 4 * optionRowPitch, optionWidth, optionRowHeight);

        return new Frame(panel, settings, arenaHeading, rulesHeading, title, status, redHeader, blueHeader, List.copyOf(redSlots), List.copyOf(blueSlots), map, mapTitle, mapStatus, ring,
                rosterLabel, List.copyOf(rosterCells), arenaShapeButton, arenaSizeButton, showArenaButton, moveArenaButton, talentsButton, sizeButton, matchButton, restoreButton, spectatorsButton, ringButton, doneButton);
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
