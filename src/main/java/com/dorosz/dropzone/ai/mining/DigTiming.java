package com.dorosz.dropzone.ai.mining;

public final class DigTiming {
    private DigTiming() {}

    public static final int MIN_TICKS = 3;
    public static final int MAX_TICKS = 600;
    public static final int CRACK_STAGES = 10;
    private static final float CORRECT_TOOL_FACTOR = 30.0F;
    private static final float WRONG_TOOL_FACTOR = 100.0F;

    public static int ticksToBreak(float hardness, float toolSpeed, boolean correctTool) {
        float speed = Math.max(1.0F, toolSpeed);
        float factor = correctTool ? CORRECT_TOOL_FACTOR : WRONG_TOOL_FACTOR;
        int ticks = (int) Math.ceil(hardness * factor / speed);
        return Math.max(MIN_TICKS, Math.min(MAX_TICKS, ticks));
    }

    public static int crackStage(int progressTicks, int requiredTicks) {
        if (requiredTicks <= 0) {
            return CRACK_STAGES - 1;
        }
        int stage = progressTicks * CRACK_STAGES / requiredTicks;
        return Math.max(0, Math.min(CRACK_STAGES - 1, stage));
    }
}
