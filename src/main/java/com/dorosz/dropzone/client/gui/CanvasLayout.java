package com.dorosz.dropzone.client.gui;

final class CanvasLayout {
    private CanvasLayout() {}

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

    enum ContentKind { CARD, WORK, CUSTOMIZE }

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

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
