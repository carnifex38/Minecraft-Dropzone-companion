package com.dorosz.dropzone.client.gui;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

abstract class ScrollingCellGrid<E> extends AbstractWidget {
    private static final int EMPTY_MESSAGE_COLOR = 0xAAAAAA;

    private final CellGridLayout layout;
    private final Component narration;
    private final Consumer<E> onPick;
    private String filter = "";
    private double scrollOffset;
    private List<E> shown = List.of();

    ScrollingCellGrid(int x, int y, int width, int height, Component title, CellGridLayout layout, Consumer<E> onPick) {
        this(x, y, width, height, title, title, layout, onPick);
    }

    ScrollingCellGrid(int x, int y, int width, int height, Component title, Component narration, CellGridLayout layout, Consumer<E> onPick) {
        super(x, y, width, height, title);
        this.narration = narration;
        this.layout = layout;
        this.onPick = onPick;
    }

    public final void setFilter(String filter) {
        this.filter = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
    }

    protected final String filter() {
        return this.filter;
    }

    protected abstract List<E> entriesToShow();

    protected abstract Component emptyMessage();

    protected abstract void renderCell(GuiGraphics g, E entry, int cellX, int cellY, boolean hovered);

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.shown = this.entriesToShow();

        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.layout.backgroundColor());

        if (this.shown.isEmpty()) {
            int padding = this.layout.emptyMessagePadding();
            g.drawWordWrap(Minecraft.getInstance().font, this.emptyMessage(), this.getX() + padding, this.getY() + padding, this.width - padding * 2, EMPTY_MESSAGE_COLOR);
            return;
        }

        this.scrollOffset = this.layout.clampScroll(this.scrollOffset, this.shown.size(), this.width, this.height);

        g.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
        for (int i = 0; i < this.shown.size(); i++) {
            int cellY = this.cellY(i);
            if (this.layout.isOutsideViewport(cellY - this.getY(), this.height)) {
                continue;
            }
            int cellX = this.cellX(i);
            this.renderCell(g, this.shown.get(i), cellX, cellY, this.cellContains(cellX, cellY, mouseX, mouseY));
        }
        g.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        for (int i = 0; i < this.shown.size(); i++) {
            if (this.cellContains(this.cellX(i), this.cellY(i), mouseX, mouseY)) {
                this.onPick.accept(this.shown.get(i));
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.scrollOffset = this.layout.scrolledByWheel(this.scrollOffset, scrollY, this.shown.size(), this.width, this.height);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.narration);
    }

    private int cellX(int index) {
        return this.getX() + this.layout.cellLeft(index, this.width);
    }

    private int cellY(int index) {
        return this.getY() + this.layout.cellTop(index, this.width, this.scrollOffset);
    }

    private boolean cellContains(int cellX, int cellY, double mouseX, double mouseY) {
        return mouseX >= cellX && mouseX < cellX + this.layout.cellWidth()
                && mouseY >= cellY && mouseY < cellY + this.layout.cellHeight();
    }
}
