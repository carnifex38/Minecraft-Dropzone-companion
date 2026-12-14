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

    public static final float HAT_TOP_ABOVE_HITBOX = 0.082F;
    public static final float CLEARANCE_ABOVE_HAT = 0.1F;
    public static final float NAME_TAG_BACKGROUND_BOTTOM_ABOVE_HITBOX = 0.275F;
    public static final float NAME_TAG_GAP_ABOVE_BAR = 0.03F;

    private HealthBarLayout() {}

    public static float lowestEdgeAboveHitbox() {
        return HAT_TOP_ABOVE_HITBOX + CLEARANCE_ABOVE_HAT;
    }

    public static float originAboveHitbox() {
        return lowestEdgeAboveHitbox() + (STRIP_BOTTOM + BORDER) * UNIT;
    }

    public static float topEdgeAboveHitbox() {
        return originAboveHitbox() - (BAR_TOP - BORDER) * UNIT;
    }

    public static float nameTagLift() {
        return Math.max(0.0F, topEdgeAboveHitbox() + NAME_TAG_GAP_ABOVE_BAR - NAME_TAG_BACKGROUND_BOTTOM_ABOVE_HITBOX);
    }
}
