package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

abstract class DialogScreen extends Screen {
    private static final double SCROLL_STEP = 16.0;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final int SCROLLBAR_GAP = 5;
    private static final int MIN_HANDLE_HEIGHT = 12;
    private static final int TRACK_COLOR = 0x33FFFFFF;

    private final List<AbstractWidget> bodyWidgets = new ArrayList<>();
    private int bodyLeft;
    private int bodyTop;
    private int bodyWidth;
    private int bodyHeight;
    private int bodyContentHeight;
    private double bodyScroll;

    protected DialogScreen(Component title) {
        super(title);
    }

    protected abstract void rebuild();

    protected final void resetWidgets() {
        this.clearWidgets();
        this.bodyWidgets.clear();
    }

    protected final void layoutBody(int left, int top, int width, int height, int contentHeight) {
        this.bodyLeft = left;
        this.bodyTop = top;
        this.bodyWidth = width;
        this.bodyHeight = Math.max(0, height);
        this.bodyContentHeight = contentHeight;
        this.bodyScroll = Mth.clamp(this.bodyScroll, 0, this.maxBodyScroll());
    }

    protected final int bodyTop() {
        return this.bodyTop;
    }

    protected final int bodyScrollPixels() {
        return (int) Math.round(this.bodyScroll);
    }

    protected final void resetBodyScroll() {
        this.bodyScroll = 0;
    }

    protected final <T extends AbstractWidget> T addBodyWidget(T widget) {
        this.addWidget(widget);
        this.bodyWidgets.add(widget);
        return widget;
    }

    private int maxBodyScroll() {
        return Math.max(0, this.bodyContentHeight - this.bodyHeight);
    }

    private boolean isOverBody(double mouseX, double mouseY) {
        return mouseX >= this.bodyLeft && mouseX < this.bodyLeft + this.bodyWidth
                && mouseY >= this.bodyTop && mouseY < this.bodyTop + this.bodyHeight;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.maxBodyScroll() > 0 && this.isOverBody(mouseX, mouseY)) {
            this.bodyScroll = Mth.clamp(this.bodyScroll - scrollY * SCROLL_STEP, 0, this.maxBodyScroll());
            this.rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.isOverBody(mouseX, mouseY)) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        for (GuiEventListener child : this.children()) {
            if (this.bodyWidgets.contains(child)) {
                continue;
            }
            if (child.mouseClicked(mouseX, mouseY, button)) {
                this.setFocused(child);
                if (button == 0) {
                    this.setDragging(true);
                }
                return true;
            }
        }
        return false;
    }

    protected void renderBodyDecorations(GuiGraphics graphics) {}

    protected final void renderBody(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int bottom = this.bodyTop + this.bodyHeight;
        graphics.enableScissor(this.bodyLeft, this.bodyTop, this.bodyLeft + this.bodyWidth, bottom);
        this.renderBodyDecorations(graphics);
        for (AbstractWidget widget : this.bodyWidgets) {
            if (widget.getBottom() > this.bodyTop && widget.getY() < bottom) {
                widget.render(graphics, mouseX, mouseY, partialTick);
            }
        }
        graphics.disableScissor();

        int maxScroll = this.maxBodyScroll();
        if (maxScroll > 0) {
            int trackX = this.bodyLeft + this.bodyWidth + SCROLLBAR_GAP;
            graphics.fill(trackX, this.bodyTop, trackX + SCROLLBAR_WIDTH, bottom, TRACK_COLOR);
            int handleHeight = Math.max(MIN_HANDLE_HEIGHT, (int) ((double) this.bodyHeight / this.bodyContentHeight * this.bodyHeight));
            int handleY = this.bodyTop + (int) ((this.bodyHeight - handleHeight) * (this.bodyScroll / maxScroll));
            graphics.fill(trackX, handleY, trackX + SCROLLBAR_WIDTH, handleY + handleHeight, GuiTheme.ACCENT_COLOR());
        }
    }
}
