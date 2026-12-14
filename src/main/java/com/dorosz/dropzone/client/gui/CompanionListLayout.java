package com.dorosz.dropzone.client.gui;

final class CompanionListLayout {
    private CompanionListLayout() {}

    static final int PADDING = 10;
    static final int TITLE_LINE = 12;
    static final int SUBTITLE_LINE = 9;
    static final int TITLE_GAP = 3;
    static final int SECTION_GAP = 6;
    static final int BUTTON_HEIGHT = 20;
    static final int BUTTON_GAP = 4;
    static final int BUTTON_GRID_HEIGHT = 2 * BUTTON_HEIGHT + BUTTON_GAP;
    static final int WIDE_DESIRED_WIDTH = 400;
    static final int WIDE_MIN_WIDTH = 340;
    static final int COMPACT_DESIRED_WIDTH = 300;
    static final int ROSTER_WIDTH = 176;
    static final int COLUMN_GAP = 8;
    static final int DETAIL_PADDING = 6;
    static final int WIDE_BODY_MAX_HEIGHT = 190;
    static final int PREVIEW_MIN_HEIGHT = 56;
    static final int STRIP_HEIGHT = 36;
    static final int STRIP_GAP = 4;
    static final int CARD_HEIGHT = 38;
    static final int EMPTY_MESSAGE_LINES = 2;
    static final int GRID_SIZE = FormationGridWidget.SIZE;

    record Rect(int left, int top, int width, int height) {
        int right() {
            return this.left + this.width;
        }

        int bottom() {
            return this.top + this.height;
        }
    }

    record Frame(boolean compact, CanvasLayout.Panel panel, int innerLeft, int innerWidth, int titleY, int subtitleY, int bodyTop,
                 Rect roster, Rect detail, Rect content, Rect buttons, int footerY, int contentViewportHeight) {}

    static CanvasLayout.Panel emptyPanel(int canvasWidth, int canvasHeight) {
        int height = 2 * PADDING + TITLE_LINE + EMPTY_MESSAGE_LINES * SUBTITLE_LINE + SECTION_GAP + BUTTON_HEIGHT;
        return CanvasLayout.dialog(canvasWidth, canvasHeight, COMPACT_DESIRED_WIDTH, height);
    }

    static int titleBlock(int subtitleLines) {
        return TITLE_LINE + Math.max(1, subtitleLines) * SUBTITLE_LINE + TITLE_GAP;
    }

    private static int wideMainBodyMin() {
        return 2 * DETAIL_PADDING + SECTION_GAP + BUTTON_GRID_HEIGHT + PREVIEW_MIN_HEIGHT;
    }

    private static int wideFormationBodyMin() {
        return 2 * DETAIL_PADDING + GRID_SIZE;
    }

    static Frame compute(int canvasWidth, int canvasHeight, boolean formationView, int subtitleLines) {
        int titleBlock = titleBlock(subtitleLines);
        int outerChrome = 2 * PADDING + titleBlock + SECTION_GAP + BUTTON_HEIGHT;
        int widePanelMax = CanvasLayout.dialog(canvasWidth, canvasHeight, WIDE_DESIRED_WIDTH, Integer.MAX_VALUE / 4).height();
        int bodyMin = formationView ? wideFormationBodyMin() : wideMainBodyMin();
        int bodyAvailable = widePanelMax - outerChrome;
        boolean wide = CanvasLayout.dialogWidth(canvasWidth, WIDE_DESIRED_WIDTH) >= WIDE_MIN_WIDTH && bodyAvailable >= bodyMin;
        return wide
                ? wideFrame(canvasWidth, canvasHeight, formationView, titleBlock, outerChrome, bodyAvailable, bodyMin)
                : compactFrame(canvasWidth, canvasHeight, formationView, titleBlock);
    }

    private static Frame wideFrame(int canvasWidth, int canvasHeight, boolean formationView, int titleBlock, int outerChrome, int bodyAvailable, int bodyMin) {
        int bodyHeight = Math.min(bodyAvailable, Math.max(WIDE_BODY_MAX_HEIGHT, bodyMin));
        CanvasLayout.Panel panel = CanvasLayout.dialog(canvasWidth, canvasHeight, WIDE_DESIRED_WIDTH, outerChrome + bodyHeight);
        int innerLeft = panel.left() + PADDING;
        int innerWidth = panel.width() - 2 * PADDING;
        int bodyTop = panel.top() + PADDING + titleBlock;
        Rect roster = new Rect(innerLeft, bodyTop, ROSTER_WIDTH, bodyHeight);
        int detailLeft = innerLeft + ROSTER_WIDTH + COLUMN_GAP;
        Rect detail = new Rect(detailLeft, bodyTop, innerWidth - ROSTER_WIDTH - COLUMN_GAP, bodyHeight);
        int contentLeft = detail.left() + DETAIL_PADDING;
        int contentWidth = detail.width() - 2 * DETAIL_PADDING;
        int contentTop = detail.top() + DETAIL_PADDING;
        Rect content;
        Rect buttons;
        if (formationView) {
            content = new Rect(contentLeft, contentTop, contentWidth, detail.bottom() - DETAIL_PADDING - contentTop);
            buttons = new Rect(innerLeft, panel.bottom() - PADDING - BUTTON_HEIGHT, innerWidth, BUTTON_HEIGHT);
        } else {
            int buttonsTop = detail.bottom() - DETAIL_PADDING - BUTTON_GRID_HEIGHT;
            content = new Rect(contentLeft, contentTop, contentWidth, buttonsTop - SECTION_GAP - contentTop);
            buttons = new Rect(contentLeft, buttonsTop, contentWidth, BUTTON_GRID_HEIGHT);
        }
        int footerY = panel.bottom() - PADDING - BUTTON_HEIGHT;
        return new Frame(false, panel, innerLeft, innerWidth, panel.top() + PADDING, panel.top() + PADDING + TITLE_LINE, bodyTop,
                roster, detail, content, buttons, footerY, content.height());
    }

    private static Frame compactFrame(int canvasWidth, int canvasHeight, boolean formationView, int titleBlock) {
        int contentHeight = formationView ? GRID_SIZE : CARD_HEIGHT + SECTION_GAP + BUTTON_GRID_HEIGHT;
        int desiredHeight = 2 * PADDING + titleBlock + STRIP_HEIGHT + STRIP_GAP + contentHeight + SECTION_GAP + BUTTON_HEIGHT;
        CanvasLayout.Panel panel = CanvasLayout.dialog(canvasWidth, canvasHeight, COMPACT_DESIRED_WIDTH, desiredHeight);
        int innerLeft = panel.left() + PADDING;
        int innerWidth = panel.width() - 2 * PADDING;
        int bodyTop = panel.top() + PADDING + titleBlock;
        Rect roster = new Rect(innerLeft, bodyTop, innerWidth, STRIP_HEIGHT);
        int contentTop = roster.bottom() + STRIP_GAP;
        int footerY = panel.bottom() - PADDING - BUTTON_HEIGHT;
        Rect content = new Rect(innerLeft, contentTop, innerWidth, contentHeight);
        int viewport = Math.max(0, footerY - SECTION_GAP - contentTop);
        Rect buttons = formationView
                ? new Rect(innerLeft, footerY, innerWidth, BUTTON_HEIGHT)
                : new Rect(innerLeft, contentTop + CARD_HEIGHT + SECTION_GAP, innerWidth, BUTTON_GRID_HEIGHT);
        return new Frame(true, panel, innerLeft, innerWidth, panel.top() + PADDING, panel.top() + PADDING + TITLE_LINE, bodyTop,
                roster, null, content, buttons, footerY, viewport);
    }
}
