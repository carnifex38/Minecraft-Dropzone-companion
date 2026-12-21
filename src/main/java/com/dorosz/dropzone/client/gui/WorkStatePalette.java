package com.dorosz.dropzone.client.gui;

final class WorkStatePalette {
    static final int WORKING = 0xFF3FB950;
    static final int PAUSED = 0xFFE2574C;

    private static final int FILL_ALPHA = 0x55000000;
    private static final int HOVERED_FILL_ALPHA = 0x80000000;
    private static final int RGB_MASK = 0x00FFFFFF;

    private WorkStatePalette() {}

    static int border(boolean working) {
        return working ? WORKING : PAUSED;
    }

    static int fill(boolean working, boolean hovered) {
        return (border(working) & RGB_MASK) | (hovered ? HOVERED_FILL_ALPHA : FILL_ALPHA);
    }
}
