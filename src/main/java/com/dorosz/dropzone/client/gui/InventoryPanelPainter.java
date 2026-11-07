package com.dorosz.dropzone.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class InventoryPanelPainter {
    private static final int TEXTURE_SIZE = 256;
    private static final int SOURCE_WIDTH = 176;
    private static final int SOURCE_HEIGHT = 166;
    private static final int CORNER = 4;
    private static final int PANEL_COLOR = 0xFFC6C6C6;
    private static final int SLOT_FRAME_U = 7;
    private static final int SLOT_FRAME_V = 141;
    private static final int SLOT_FRAME_SIZE = 18;

    private InventoryPanelPainter() {}

    static void drawPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        int farU = SOURCE_WIDTH - CORNER;
        int farV = SOURCE_HEIGHT - CORNER;
        graphics.fill(x + CORNER, y + CORNER, x + width - CORNER, y + height - CORNER, PANEL_COLOR);
        graphics.blit(texture, x, y, 0, 0, CORNER, CORNER);
        graphics.blit(texture, x + width - CORNER, y, farU, 0, CORNER, CORNER);
        graphics.blit(texture, x, y + height - CORNER, 0, farV, CORNER, CORNER);
        graphics.blit(texture, x + width - CORNER, y + height - CORNER, farU, farV, CORNER, CORNER);
        graphics.blit(texture, x + CORNER, y, width - 2 * CORNER, CORNER, CORNER, 0, SOURCE_WIDTH - 2 * CORNER, CORNER, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(texture, x + CORNER, y + height - CORNER, width - 2 * CORNER, CORNER, CORNER, farV, SOURCE_WIDTH - 2 * CORNER, CORNER, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(texture, x, y + CORNER, CORNER, height - 2 * CORNER, 0, CORNER, CORNER, SOURCE_HEIGHT - 2 * CORNER, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(texture, x + width - CORNER, y + CORNER, CORNER, height - 2 * CORNER, farU, CORNER, CORNER, SOURCE_HEIGHT - 2 * CORNER, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    static void drawSlotFrame(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
        graphics.blit(texture, x, y, SLOT_FRAME_U, SLOT_FRAME_V, SLOT_FRAME_SIZE, SLOT_FRAME_SIZE);
    }
}
