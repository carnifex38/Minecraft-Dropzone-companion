package com.dorosz.dropzone.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class ChoiceScrollBar extends AbstractWidget {
    private static final int TRACK_COLOR = 0x33FFFFFF;

    private final int optionCount;
    private final int firstVisible;

    public ChoiceScrollBar(int x, int y, int h, int optionCount, int firstVisible) {
        super(x, y, CanvasLayout.CHOICE_SCROLLBAR_WIDTH, h, Component.empty());
        this.optionCount = optionCount;
        this.firstVisible = firstVisible;
        this.active = false;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, TRACK_COLOR);
        int thumbHeight = CanvasLayout.choiceThumbHeight(this.height, this.optionCount);
        int thumbTop = CanvasLayout.choiceThumbTop(this.getY(), this.height, this.firstVisible, this.optionCount);
        g.fill(this.getX(), thumbTop, this.getX() + this.width, thumbTop + thumbHeight, GuiTheme.ACCENT_COLOR());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }
}
