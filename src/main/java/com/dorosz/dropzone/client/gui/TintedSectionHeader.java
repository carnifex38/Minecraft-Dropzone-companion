package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class TintedSectionHeader extends AbstractWidget {
    private final int color;

    public TintedSectionHeader(int x, int y, int w, Component text, int color) {
        super(x, y, w, 10, text);
        this.color = color;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        g.drawString(font, this.getMessage(), this.getX(), this.getY(), this.color, true);
        int textWidth = font.width(this.getMessage());
        int lineY = this.getY() + font.lineHeight / 2;
        g.fill(this.getX() + textWidth + 6, lineY, this.getX() + this.width, lineY + 1, this.color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
