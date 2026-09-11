package com.dorosz.dropzone.client.gui;

import net.minecraft.client.gui.GuiGraphics;

public final class GuiTheme {
    private GuiTheme() {}

    public static final int CARD_BG = 0xCC141414;
    public static final int CARD_BORDER = 0xFF3A3A3A;

    public static int ACCENT_COLOR() {
        return 0xFF4FD1A5;
    }

    public static int DANGER_COLOR() {
        return 0xFFE2574C;
    }

    public static void drawPanel(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        drawPanelFill(guiGraphics, x1, y1, x2, y2);
        drawPanelBorder(guiGraphics, x1, y1, x2, y2);
    }

    public static void drawPanelFill(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        guiGraphics.fill(x1, y1, x2, y2, CARD_BG);
    }

    public static void drawPanelBorder(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        drawPanelBorder(guiGraphics, x1, y1, x2, y2, CARD_BORDER);
    }

    public static void drawPanelBorder(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, int color) {
        guiGraphics.fill(x1, y1, x2, y1 + 1, color);
        guiGraphics.fill(x1, y2 - 1, x2, y2, color);
        guiGraphics.fill(x1, y1, x1 + 1, y2, color);
        guiGraphics.fill(x2 - 1, y1, x2, y2, color);
    }

    public static int centeredTextY(int boxY, int boxHeight, int textHeight) {
        return boxY + Math.round((boxHeight - textHeight) / 2.0F);
    }
}
