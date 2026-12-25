package com.dorosz.dropzone.client.gui;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractScrollWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class ScrollableTextBox extends AbstractScrollWidget {
    private static final int PADDING = 6;
    private static final int BACKGROUND_COLOR = 0x14FFFFFF;
    private static final int BORDER_COLOR = 0x40FFFFFF;
    private static final int SCROLLBAR_TRACK_COLOR = 0x20FFFFFF;
    private static final int SCROLLBAR_THUMB_COLOR = 0x80FFFFFF;
    private static final int SCROLLBAR_WIDTH = 2;
    private static final int SCROLLBAR_RIGHT_INSET = 4;
    private static final int SCROLLBAR_VERTICAL_INSET = 2;

    private final List<FormattedCharSequence> lines;
    private boolean draggingThumb;

    public ScrollableTextBox(int x, int y, int w, int h, Component text) {
        super(x, y, w, h, text);
        this.lines = Minecraft.getInstance().font.split(text, w - PADDING * 2);
    }

    public boolean takesTheWheelAt(double mouseX, double mouseY) {
        return this.scrollbarVisible() && this.isMouseOver(mouseX, mouseY);
    }

    @Override
    protected int getInnerHeight() {
        return this.lines.size() * Minecraft.getInstance().font.lineHeight + PADDING * 2;
    }

    @Override
    protected double scrollRate() {
        return Minecraft.getInstance().font.lineHeight;
    }

    @Override
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int lineY = this.getY() + PADDING;
        for (FormattedCharSequence line : this.lines) {
            g.drawString(font, line, this.getX() + PADDING, lineY, 0xD9FFFFFF, true);
            lineY += font.lineHeight;
        }
    }

    @Override
    protected void renderBackground(GuiGraphics g) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, BACKGROUND_COLOR);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, BORDER_COLOR);
        g.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, BORDER_COLOR);
    }

    @Override
    protected void renderDecorations(GuiGraphics g) {
        if (!this.scrollbarVisible()) {
            return;
        }
        int trackLeft = this.scrollbarLeft();
        int trackTop = this.getY() + SCROLLBAR_VERTICAL_INSET;
        int trackHeight = this.height - SCROLLBAR_VERTICAL_INSET * 2;
        int thumbHeight = this.thumbHeight(trackHeight);
        int thumbY = trackTop + (trackHeight - thumbHeight) * (int) this.scrollAmount() / this.getMaxScrollAmount();
        g.fill(trackLeft, trackTop, trackLeft + SCROLLBAR_WIDTH, trackTop + trackHeight, SCROLLBAR_TRACK_COLOR);
        g.fill(trackLeft, thumbY, trackLeft + SCROLLBAR_WIDTH, thumbY + thumbHeight, SCROLLBAR_THUMB_COLOR);
    }

    private int scrollbarLeft() {
        return this.getX() + this.width - SCROLLBAR_RIGHT_INSET;
    }

    private int thumbHeight(int trackHeight) {
        return Math.max(8, trackHeight * this.height / this.getInnerHeight());
    }

    private boolean withinThumbColumn(double mouseX, double mouseY) {
        int left = this.scrollbarLeft();
        return mouseX >= left && mouseX < left + SCROLLBAR_WIDTH
                && mouseY >= this.getY() && mouseY < this.getY() + this.height;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.visible) {
            return false;
        }
        boolean overContent = this.withinContentAreaPoint(mouseX, mouseY);
        boolean overThumb = this.scrollbarVisible() && button == 0 && this.withinThumbColumn(mouseX, mouseY);
        if (overThumb) {
            this.draggingThumb = true;
            return true;
        }
        return overContent;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.draggingThumb = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.visible || !this.isFocused() || !this.draggingThumb) {
            return false;
        }
        if (mouseY < this.getY()) {
            this.setScrollAmount(0.0);
        } else if (mouseY > this.getY() + this.height) {
            this.setScrollAmount(this.getMaxScrollAmount());
        } else {
            int trackHeight = this.height - SCROLLBAR_VERTICAL_INSET * 2;
            int thumbHeight = this.thumbHeight(trackHeight);
            double dragScale = Math.max(1, this.getMaxScrollAmount() / Math.max(1, trackHeight - thumbHeight));
            this.setScrollAmount(this.scrollAmount() + dragY * dragScale);
        }
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
