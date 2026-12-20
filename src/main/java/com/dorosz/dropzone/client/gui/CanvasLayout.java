package com.dorosz.dropzone.client.gui;

final class CanvasLayout {
    private CanvasLayout() {}

    static final int NAV_ROW_HEIGHT = 24;
    static final int NAV_ROW_GAP = 4;
    static final int COMFORTABLE_WIDTH = 480;
    static final int COMFORTABLE_HEIGHT = 300;

    static final int ROOMY_MARGIN = 10;
    static final int TIGHT_MARGIN = 6;

    static final int ROOMY_TITLE_Y = 12;
    static final int ROOMY_CONTENT_TOP = 34;
    static final int ROOMY_BOTTOM_MARGIN = 10;
    static final int TIGHT_TITLE_Y = 6;
    static final int TIGHT_CONTENT_TOP = 20;
    static final int TIGHT_BOTTOM_MARGIN = 6;
    static final int MAX_PANEL_HEIGHT = 360;

    static final int WORK_LIST_MAX_WIDTH = 150;
    static final int WORK_LIST_MIN_WIDTH = 112;
    static final int CARD_TARGET_MIN_WIDTH = 210;
    static final int CARD_ABS_MIN_WIDTH = 150;
    static final int CARD_MAX_WIDTH = 360;
    static final int BEHAVIOR_WIDE_CARD_MAX_WIDTH = 520;
    static final int CARD_INNER_PADDING = 14;
    static final int CHOICE_COLUMN_GAP = 6;
    static final int TOGGLE_SIDE_PADDING = 6;
    static final int TOGGLE_SWITCH_WIDTH = 26;
    static final int TOGGLE_COLUMN_GAP = 6;
    static final int HINT_PANEL_COMPACT_BELOW_CARD_HEIGHT = 280;
    static final int HINT_PREVIEW_MIN_PANEL_WIDTH = 280;
    static final int HINT_PANEL_GAP = 6;
    static final int HINT_PANEL_PADDING = 8;
    static final int HINT_PANEL_TITLE_GAP = 3;
    static final int HINT_PANEL_CHIP_GAP = 4;
    static final int HINT_PANEL_CHIP_VERTICAL_PADDING = 1;
    static final int HINT_PREVIEW_MAX_SIZE = 56;
    static final int HINT_PREVIEW_MIN_SIZE = 48;
    static final int HINT_BODY_LINES_FULL = 4;
    static final int HINT_BODY_LINES_COMPACT = 3;
    static final int HINT_BODY_LINES_MIN = 2;
    static final int FONT_LINE_HEIGHT = 9;
    static final int TEXT_SCALE_MIN_GUI_SCALE = 3;
    static final double SCALE_ROUNDING_SLACK = 0.001;
    static final int WIDEST_CHOICE_LABEL = 96;
    static final int CHOICE_LABEL_PADDING = 10;
    static final int CHOICE_TICK_ALLOWANCE = 14;
    static final int CHOICE_OPTION_VERTICAL_PADDING = 11;
    static final int CHOICE_HEADING_LINE_GAP = 1;
    static final int CHOICE_BOX_PADDING = 4;
    static final int CHOICE_LABEL_GAP = 3;
    static final int CHOICE_OPTION_GAP = 4;
    static final int MAX_VISIBLE_CHOICE_OPTIONS = 6;
    static final int CHOICE_SCROLLBAR_WIDTH = 2;
    static final int CHOICE_SCROLLBAR_MIN_THUMB = 8;
    static final int BEHAVIOR_WIDE_CARD_MIN_WIDTH =
            4 * choiceColumnMinWidth(4, textScale(TEXT_SCALE_MIN_GUI_SCALE)) + 3 * CHOICE_COLUMN_GAP + 2 * CARD_INNER_PADDING;

    static final int CUSTOMIZE_LEFT_MAX_WIDTH = 190;
    static final int CUSTOMIZE_RIGHT_MAX_WIDTH = 180;
    static final int CUSTOMIZE_LEFT_MIN_WIDTH = 100;
    static final int CUSTOMIZE_RIGHT_MIN_WIDTH = 120;
    static final int CUSTOMIZE_ROOMY_GAP = 24;
    static final int CUSTOMIZE_TIGHT_GAP = 10;

    static final int INVENTORY_MARGIN = 4;
    static final int INVENTORY_TITLE_EXTENT = 12;

    static final int DIALOG_ROOMY_TOP_MARGIN = 24;
    static final int DIALOG_TIGHT_TOP_MARGIN = 8;
    static final int DIALOG_BOTTOM_MARGIN = 8;

    enum RailMode {
        FULL(132),
        COMPACT(98),
        ICONS(30);

        final int width;

        RailMode(int width) {
            this.width = width;
        }

        boolean showsLabels() {
            return this != ICONS;
        }
    }

    enum ContentKind { CARD, BEHAVIOR, WORK, CUSTOMIZE }

    record Cluster(
            RailMode rail, int railX, int contentX, int columnGap,
            int workListWidth, int cardX, int cardWidth,
            int customizeLeftWidth, int customizeRightWidth, int customizeGap,
            int contentRight, int titleY, int panelTop, int panelBottom, boolean tight
    ) {
        int railWidth() {
            return this.rail.width;
        }

        int workListX() {
            return this.contentX;
        }

        int customizeLeftX() {
            return this.contentX;
        }

        int customizeRightX() {
            return this.contentX + this.customizeLeftWidth + this.customizeGap;
        }
    }

    record Panel(int left, int top, int width, int height) {
        int right() {
            return this.left + this.width;
        }

        int bottom() {
            return this.top + this.height;
        }
    }

    static int sideMargin(int canvasWidth) {
        return canvasWidth < COMFORTABLE_WIDTH ? TIGHT_MARGIN : ROOMY_MARGIN;
    }

    static boolean isTight(int canvasHeight) {
        return canvasHeight < COMFORTABLE_HEIGHT;
    }

    static RailMode railMode(int canvasWidth) {
        int margin = sideMargin(canvasWidth);
        for (RailMode mode : new RailMode[]{RailMode.FULL, RailMode.COMPACT}) {
            int widestNeed = 2 * margin + mode.width + 2 * margin + WORK_LIST_MAX_WIDTH + CARD_TARGET_MIN_WIDTH;
            if (canvasWidth >= widestNeed) {
                return mode;
            }
        }
        return RailMode.ICONS;
    }

    static Cluster cluster(int canvasWidth, int canvasHeight, ContentKind kind) {
        int margin = sideMargin(canvasWidth);
        RailMode rail = railMode(canvasWidth);
        int workListWidth = 0;
        int cardWidth = 0;
        int cardOffset = 0;
        int customizeLeft = 0;
        int customizeRight = 0;
        int customizeGap = 0;
        int contentWidth;

        switch (kind) {
            case WORK -> {
                int fixed = 4 * margin + rail.width;
                workListWidth = clamp(canvasWidth - fixed - CARD_TARGET_MIN_WIDTH, WORK_LIST_MIN_WIDTH, WORK_LIST_MAX_WIDTH);
                cardWidth = clamp(canvasWidth - fixed - workListWidth, CARD_ABS_MIN_WIDTH, CARD_MAX_WIDTH);
                cardOffset = workListWidth + margin;
                contentWidth = cardOffset + cardWidth;
            }
            case CUSTOMIZE -> {
                int available = canvasWidth - 3 * margin - rail.width;
                int roomyWidth = CUSTOMIZE_LEFT_MAX_WIDTH + CUSTOMIZE_ROOMY_GAP + CUSTOMIZE_RIGHT_MAX_WIDTH;
                if (available >= roomyWidth) {
                    customizeGap = CUSTOMIZE_ROOMY_GAP;
                    customizeLeft = CUSTOMIZE_LEFT_MAX_WIDTH;
                    customizeRight = CUSTOMIZE_RIGHT_MAX_WIDTH;
                } else {
                    customizeGap = CUSTOMIZE_TIGHT_GAP;
                    int usable = Math.max(available - customizeGap, CUSTOMIZE_LEFT_MIN_WIDTH + CUSTOMIZE_RIGHT_MIN_WIDTH);
                    int designUsable = CUSTOMIZE_LEFT_MAX_WIDTH + CUSTOMIZE_RIGHT_MAX_WIDTH;
                    customizeLeft = clamp(Math.round((float) usable * CUSTOMIZE_LEFT_MAX_WIDTH / designUsable), CUSTOMIZE_LEFT_MIN_WIDTH, CUSTOMIZE_LEFT_MAX_WIDTH);
                    customizeRight = clamp(usable - customizeLeft, CUSTOMIZE_RIGHT_MIN_WIDTH, CUSTOMIZE_RIGHT_MAX_WIDTH);
                }
                contentWidth = customizeLeft + customizeGap + customizeRight;
            }
            case BEHAVIOR -> {
                int available = canvasWidth - 3 * margin - rail.width;
                int maxWidth = available >= BEHAVIOR_WIDE_CARD_MIN_WIDTH ? BEHAVIOR_WIDE_CARD_MAX_WIDTH : CARD_MAX_WIDTH;
                cardWidth = clamp(available, CARD_ABS_MIN_WIDTH, maxWidth);
                contentWidth = cardWidth;
            }
            default -> {
                cardWidth = clamp(canvasWidth - 3 * margin - rail.width, CARD_ABS_MIN_WIDTH, CARD_MAX_WIDTH);
                contentWidth = cardWidth;
            }
        }

        int clusterWidth = rail.width + margin + contentWidth;
        int railX = Math.max(margin, (canvasWidth - clusterWidth) / 2);
        int contentX = railX + rail.width + margin;

        boolean tight = isTight(canvasHeight);
        int titleY = tight ? TIGHT_TITLE_Y : ROOMY_TITLE_Y;
        int contentTop = tight ? TIGHT_CONTENT_TOP : ROOMY_CONTENT_TOP;
        int bottomMargin = tight ? TIGHT_BOTTOM_MARGIN : ROOMY_BOTTOM_MARGIN;
        int availableHeight = Math.max(0, canvasHeight - contentTop - bottomMargin);
        int panelHeight = Math.min(availableHeight, MAX_PANEL_HEIGHT);
        int panelTop = contentTop + (availableHeight - panelHeight) / 2;

        return new Cluster(
                rail, railX, contentX, margin,
                workListWidth, contentX + cardOffset, cardWidth,
                customizeLeft, customizeRight, customizeGap,
                contentX + contentWidth, titleY, panelTop, panelTop + panelHeight, tight
        );
    }

    static int inventoryLeft(int canvasWidth, int imageWidth, int accessoryWidth) {
        int ideal = (canvasWidth - imageWidth) / 2;
        int max = canvasWidth - imageWidth - INVENTORY_MARGIN;
        if (max < 0) {
            return ideal;
        }
        int min = Math.min(accessoryWidth + INVENTORY_MARGIN, max);
        return clamp(ideal, min, max);
    }

    static int inventoryTop(int canvasHeight, int imageHeight, int bottomPanelHeight) {
        int ideal = (canvasHeight - imageHeight) / 2;
        int min = INVENTORY_TITLE_EXTENT + INVENTORY_MARGIN;
        int max = Math.max(min, canvasHeight - imageHeight - bottomPanelHeight - INVENTORY_MARGIN);
        return clamp(ideal, min, max);
    }

    static boolean bottomPanelFits(int canvasHeight, int imageHeight, int bottomPanelHeight, int clippableFooterHeight) {
        int top = inventoryTop(canvasHeight, imageHeight, bottomPanelHeight);
        return top + imageHeight + bottomPanelHeight - clippableFooterHeight <= canvasHeight;
    }

    static int dialogWidth(int canvasWidth, int desiredWidth) {
        return Math.max(0, Math.min(desiredWidth, canvasWidth - 2 * sideMargin(canvasWidth)));
    }

    static Panel dialog(int canvasWidth, int canvasHeight, int desiredWidth, int desiredHeight) {
        int topMargin = isTight(canvasHeight) ? DIALOG_TIGHT_TOP_MARGIN : DIALOG_ROOMY_TOP_MARGIN;
        int width = dialogWidth(canvasWidth, desiredWidth);
        int height = Math.max(0, Math.min(desiredHeight, canvasHeight - topMargin - DIALOG_BOTTOM_MARGIN));
        int top = Math.max(topMargin, (canvasHeight - height) / 2);
        return new Panel((canvasWidth - width) / 2, top, width, height);
    }

    static boolean compactHintPanel(int cardHeight) {
        return cardHeight < HINT_PANEL_COMPACT_BELOW_CARD_HEIGHT;
    }

    static float textScale(int guiScale) {
        return guiScale >= TEXT_SCALE_MIN_GUI_SCALE ? (guiScale - 1f) / guiScale : 1f;
    }

    static int scaledLineHeight(float textScale) {
        return Math.round(FONT_LINE_HEIGHT * textScale);
    }

    static int choiceOptionHeight(int lineHeight) {
        return lineHeight + CHOICE_OPTION_VERTICAL_PADDING;
    }


    static int choiceBoxHeadingHeight(int lineHeight, int subtitleLines) {
        return lineHeight + CHOICE_HEADING_LINE_GAP + subtitleLines * lineHeight + CHOICE_LABEL_GAP;
    }

    static int choiceBoxHeight(int optionCount, int lineHeight) {
        int options = optionCount * choiceOptionHeight(lineHeight) + Math.max(0, optionCount - 1) * CHOICE_OPTION_GAP;
        return 2 * CHOICE_BOX_PADDING + options;
    }

    static int visibleChoiceOptions(int optionCount) {
        return Math.min(optionCount, MAX_VISIBLE_CHOICE_OPTIONS);
    }

    static int clampFirstVisibleChoice(int first, int optionCount) {
        return Math.max(0, Math.min(first, optionCount - visibleChoiceOptions(optionCount)));
    }

    static int firstVisibleChoiceShowing(int selectedIndex, int optionCount) {
        return clampFirstVisibleChoice(selectedIndex - visibleChoiceOptions(optionCount) + 1, optionCount);
    }

    static int choiceThumbHeight(int trackHeight, int optionCount) {
        int visible = visibleChoiceOptions(optionCount);
        return Math.min(trackHeight, Math.max(CHOICE_SCROLLBAR_MIN_THUMB, trackHeight * visible / Math.max(1, optionCount)));
    }

    static int choiceThumbTop(int trackTop, int trackHeight, int first, int optionCount) {
        int hidden = optionCount - visibleChoiceOptions(optionCount);
        if (hidden <= 0) {
            return trackTop;
        }
        return trackTop + (trackHeight - choiceThumbHeight(trackHeight, optionCount)) * clampFirstVisibleChoice(first, optionCount) / hidden;
    }

    static int firstVisibleChoiceForThumbCentre(double mouseY, int trackTop, int trackHeight, int optionCount) {
        int hidden = optionCount - visibleChoiceOptions(optionCount);
        int travel = trackHeight - choiceThumbHeight(trackHeight, optionCount);
        if (hidden <= 0 || travel <= 0) {
            return 0;
        }
        double fraction = (mouseY - trackTop - choiceThumbHeight(trackHeight, optionCount) / 2.0D) / travel;
        return clampFirstVisibleChoice((int) Math.round(fraction * hidden), optionCount);
    }

    static int hintBodyLines(boolean compact, float textScale) {
        int base = compact ? HINT_BODY_LINES_COMPACT : HINT_BODY_LINES_FULL;
        return Math.max(HINT_BODY_LINES_MIN, (int) Math.ceil(base * textScale - SCALE_ROUNDING_SLACK));
    }

    static int hintPanelHeight(boolean compact, int lineHeight, int bodyLines) {
        int chipRow = compact ? 0 : HINT_PANEL_CHIP_GAP + lineHeight + 2 * HINT_PANEL_CHIP_VERTICAL_PADDING;
        int textHeight = 2 * HINT_PANEL_PADDING + lineHeight + HINT_PANEL_TITLE_GAP + bodyLines * lineHeight + chipRow;
        return compact ? textHeight : Math.max(textHeight, 2 * HINT_PANEL_PADDING + HINT_PREVIEW_MIN_SIZE);
    }

    static int hintPreviewSize(int panelWidth, boolean compact, int panelHeight) {
        if (compact || panelWidth < HINT_PREVIEW_MIN_PANEL_WIDTH) {
            return 0;
        }
        return Math.min(HINT_PREVIEW_MAX_SIZE, panelHeight - 2 * HINT_PANEL_PADDING);
    }

    static int[] shareWidths(int[] natural, int budget) {
        int count = natural.length;
        int[] widths = new int[count];
        boolean[] settled = new boolean[count];
        int remaining = Math.max(0, budget);
        int unsettled = count;
        while (unsettled > 0) {
            int share = remaining / unsettled;
            boolean settledOne = false;
            for (int i = 0; i < count; i++) {
                if (!settled[i] && natural[i] <= share) {
                    widths[i] = natural[i];
                    settled[i] = true;
                    remaining -= natural[i];
                    unsettled--;
                    settledOne = true;
                }
            }
            if (!settledOne) {
                for (int i = 0; i < count; i++) {
                    if (!settled[i]) {
                        widths[i] = share;
                    }
                }
                break;
            }
        }
        return widths;
    }

    static int choiceColumnMinWidth(int columns, float textScale) {
        int fourColumnMin = (int) Math.ceil(WIDEST_CHOICE_LABEL * textScale - SCALE_ROUNDING_SLACK) + CHOICE_LABEL_PADDING
                + 2 * CHOICE_BOX_PADDING;
        return columns >= 4 ? fourColumnMin : columns == 2 ? fourColumnMin + CHOICE_TICK_ALLOWANCE : 0;
    }

    static int choiceColumns(int innerWidth, float textScale) {
        if (innerWidth >= 4 * choiceColumnMinWidth(4, textScale) + 3 * CHOICE_COLUMN_GAP) {
            return 4;
        }
        if (innerWidth >= 2 * choiceColumnMinWidth(2, textScale) + CHOICE_COLUMN_GAP) {
            return 2;
        }
        return 1;
    }

    static int choiceColumnWidth(int innerWidth, int columns) {
        return (innerWidth - (columns - 1) * CHOICE_COLUMN_GAP) / columns;
    }

    static int toggleWidthShowing(int labelWidth) {
        return labelWidth + 3 * TOGGLE_SIDE_PADDING + TOGGLE_SWITCH_WIDTH;
    }

    static int toggleLabelSpace(int toggleWidth) {
        return toggleWidth - 3 * TOGGLE_SIDE_PADDING - TOGGLE_SWITCH_WIDTH;
    }

    static int toggleColumns(int innerWidth, int widestLabelWidth) {
        return innerWidth >= 2 * toggleWidthShowing(widestLabelWidth) + TOGGLE_COLUMN_GAP ? 2 : 1;
    }

    static int toggleColumnX(int left, int innerWidth, int columns, int column) {
        return left + column * (toggleColumnWidth(innerWidth, columns) + TOGGLE_COLUMN_GAP);
    }

    static int toggleColumnWidth(int innerWidth, int columns) {
        return (innerWidth - (columns - 1) * TOGGLE_COLUMN_GAP) / columns;
    }

    static int toggleCellWidth(int innerWidth, int columns, int column) {
        return column == columns - 1
                ? innerWidth - column * (toggleColumnWidth(innerWidth, columns) + TOGGLE_COLUMN_GAP)
                : toggleColumnWidth(innerWidth, columns);
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
