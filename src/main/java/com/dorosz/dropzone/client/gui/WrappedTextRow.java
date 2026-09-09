package com.dorosz.dropzone.client.gui;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class WrappedTextRow extends AbstractWidget {
    private final List<FormattedCharSequence> lines;

    public WrappedTextRow(int x, int y, int w, Component text) {
        super(x, y, w, computeHeight(text, w), text);
        this.lines = Minecraft.getInstance().font.split(text, w);
    }

    private static int computeHeight(Component text, int w) {
        Font font = Minecraft.getInstance().font;
        int lineCount = Math.max(1, font.split(text, w).size());
        return lineCount * font.lineHeight + 2;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int lineY = this.getY();
        for (FormattedCharSequence line : this.lines) {
            g.drawString(font, line, this.getX(), lineY, 0xB3FFFFFF, true);
            lineY += font.lineHeight;
        }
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
