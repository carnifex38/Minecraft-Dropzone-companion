package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class TintedSectionHeader extends AbstractWidget {
    private static final int RULE_GAP = 6;
    private static final int MIN_RULE_WIDTH = 8;

    private final int color;
    private final FormattedCharSequence text;

    public TintedSectionHeader(int x, int y, int w, Component text, int color) {
        super(x, y, w, 10, text);
        this.color = color;
        this.text = GuiText.fit(Minecraft.getInstance().font, text, w - RULE_GAP - MIN_RULE_WIDTH);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        g.drawString(font, this.text, this.getX(), this.getY(), this.color, true);
        int textWidth = font.width(this.text);
        int lineY = this.getY() + font.lineHeight / 2;
        g.fill(this.getX() + textWidth + RULE_GAP, lineY, this.getX() + this.width, lineY + 1, this.color);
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
