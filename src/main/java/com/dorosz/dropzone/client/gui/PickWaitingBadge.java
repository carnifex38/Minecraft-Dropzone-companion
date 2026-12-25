package com.dorosz.dropzone.client.gui;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class PickWaitingBadge {
    private PickWaitingBadge() {}

    private static final int SIZE = 9;
    private static final int OVERHANG = 3;
    private static final int PLUS_INSET = 2;
    private static final int PLUS_THICKNESS = 1;
    private static final long PULSE_MILLIS = 1400L;
    private static final int OUTLINE_COLOR = 0xFF2A1E00;
    private static final int RESTING_GOLD = 0xFFF2C94C;
    private static final int BRIGHT_GOLD = 0xFFFFF1A8;

    static void drawOnFaceCorner(GuiGraphics g, int faceRight, int faceTop) {
        int left = faceRight - SIZE + OVERHANG;
        int top = faceTop - OVERHANG;
        g.fill(left, top, left + SIZE, top + SIZE, OUTLINE_COLOR);
        g.fill(left + 1, top + 1, left + SIZE - 1, top + SIZE - 1, pulsingGold(Util.getMillis()));
        int middle = SIZE / 2;
        g.fill(left + PLUS_INSET, top + middle, left + SIZE - PLUS_INSET, top + middle + PLUS_THICKNESS, OUTLINE_COLOR);
        g.fill(left + middle, top + PLUS_INSET, left + middle + PLUS_THICKNESS, top + SIZE - PLUS_INSET, OUTLINE_COLOR);
    }

    static int pulsingGold(long millis) {
        float phase = (millis % PULSE_MILLIS) / (float) PULSE_MILLIS;
        float glow = 0.5F - 0.5F * Mth.cos(phase * Mth.TWO_PI);
        return FastColor.ARGB32.lerp(glow, RESTING_GOLD, BRIGHT_GOLD);
    }
}
