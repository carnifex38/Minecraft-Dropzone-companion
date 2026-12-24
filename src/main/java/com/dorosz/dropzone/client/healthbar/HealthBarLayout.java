package com.dorosz.dropzone.client.healthbar;

public final class HealthBarLayout {
    public static final float UNIT = 0.025F;
    public static final float BAR_WIDTH = 40.0F;
    public static final float BAR_HEIGHT = 4.0F;
    public static final float STRIP_HEIGHT = 2.0F;
    public static final float BORDER = 1.0F;

    public static final float LEFT = -BAR_WIDTH / 2.0F;
    public static final float RIGHT = BAR_WIDTH / 2.0F;
    public static final float STRIP_BOTTOM = 0.0F;
    public static final float STRIP_TOP = STRIP_BOTTOM - STRIP_HEIGHT;
    public static final float BAR_BOTTOM = STRIP_TOP - 2.0F * BORDER;
    public static final float BAR_TOP = BAR_BOTTOM - BAR_HEIGHT;
    public static final float SECOND_STRIP_TOP = STRIP_BOTTOM + BORDER;
    public static final float SECOND_STRIP_BOTTOM = SECOND_STRIP_TOP + STRIP_HEIGHT;

    public static final float HAT_TOP_ABOVE_FIGURE_HEIGHT = 0.082F;
    public static final float CLEARANCE_ABOVE_HAT = 0.1F;
    public static final float NAME_TAG_BACKGROUND_BOTTOM_ABOVE_FIGURE_HEIGHT = 0.275F;
    public static final float NAME_TAG_GAP_ABOVE_BAR = 0.03F;

    private HealthBarLayout() {}

    public static float lowestEdgeAboveFigureHeight() {
        return HAT_TOP_ABOVE_FIGURE_HEIGHT + CLEARANCE_ABOVE_HAT;
    }

    public static float originAboveFigureHeight() {
        return lowestEdgeAboveFigureHeight() + (STRIP_BOTTOM + BORDER) * UNIT;
    }

    public static float topEdgeAboveFigureHeight() {
        return originAboveFigureHeight() - (BAR_TOP - BORDER) * UNIT;
    }

    public static float staminaStripTop(boolean underAManaStrip) {
        return underAManaStrip ? SECOND_STRIP_TOP : STRIP_TOP;
    }

    public static float staminaStripBottom(boolean underAManaStrip) {
        return underAManaStrip ? SECOND_STRIP_BOTTOM : STRIP_BOTTOM;
    }

    public static float nameTagLift() {
        return Math.max(0.0F, topEdgeAboveFigureHeight() + NAME_TAG_GAP_ABOVE_BAR - NAME_TAG_BACKGROUND_BOTTOM_ABOVE_FIGURE_HEIGHT);
    }
}
