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
import net.minecraft.util.Mth;

public final class ScrollableTextBox extends AbstractWidget {
    private static final int PADDING = 6;
    private static final int BACKGROUND_COLOR = 0x14FFFFFF;
    private static final int BORDER_COLOR = 0x40FFFFFF;
    private static final int SCROLLBAR_TRACK_COLOR = 0x20FFFFFF;
    private static final int SCROLLBAR_THUMB_COLOR = 0x80FFFFFF;

    private final List<FormattedCharSequence> lines;
    private int scrollOffset;

    public ScrollableTextBox(int x, int y, int w, int h, Component text) {
        super(x, y, w, h, text);
        this.lines = Minecraft.getInstance().font.split(text, w - PADDING * 2);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, BACKGROUND_COLOR);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, BORDER_COLOR);
        g.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, BORDER_COLOR);

        Font font = Minecraft.getInstance().font;
        g.enableScissor(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1);
        int lineY = this.getY() + PADDING - this.scrollOffset;
        for (FormattedCharSequence line : this.lines) {
            g.drawString(font, line, this.getX() + PADDING, lineY, 0xD9FFFFFF, true);
            lineY += font.lineHeight;
        }
        g.disableScissor();

        int maxScroll = this.maxScroll();
        if (maxScroll > 0) {
            int trackX = this.getX() + this.width - 4;
            int trackTop = this.getY() + 2;
            int trackHeight = this.height - 4;
            int thumbHeight = Math.max(8, trackHeight * this.height / this.contentHeight());
            int thumbY = trackTop + (trackHeight - thumbHeight) * this.scrollOffset / maxScroll;
            g.fill(trackX, trackTop, trackX + 2, trackTop + trackHeight, SCROLLBAR_TRACK_COLOR);
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, SCROLLBAR_THUMB_COLOR);
        }
    }

    private int contentHeight() {
        return this.lines.size() * Minecraft.getInstance().font.lineHeight + PADDING * 2;
    }

    private int maxScroll() {
        return Math.max(0, this.contentHeight() - this.height);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = this.maxScroll();
        if (!this.isMouseOver(mouseX, mouseY) || maxScroll <= 0) {
            return false;
        }
        this.scrollOffset = Mth.clamp(this.scrollOffset - (int) (scrollY * Minecraft.getInstance().font.lineHeight), 0, maxScroll);
        return true;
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
