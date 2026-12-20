package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.growth.view.GrowthTreeLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class GrowthTreeBackdrop extends AbstractWidget {
    record Fill(GrowthTreeLayout.Rect rect, int color) {}

    record Label(GrowthTreeLayout.Rect rect, Component text, int color) {}

    record Column(int x, int width, boolean closeTop, boolean closeBottom) {}

    private static final int BOX_FILL = 0x55000000;
    private static final int BOX_BORDER = 0x40FFFFFF;

    private final List<Column> columns;
    private final List<Fill> fills;
    private final List<Label> labels;
    private final float textScale;

    GrowthTreeBackdrop(int x, int y, int w, int h, float textScale, List<Column> columns, List<Fill> fills, List<Label> labels) {
        super(x, y, w, h, Component.empty());
        this.textScale = textScale;
        this.columns = List.copyOf(columns);
        this.fills = List.copyOf(fills);
        this.labels = List.copyOf(labels);
        this.active = false;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int top = this.getY();
        int bottom = this.getY() + this.height;
        for (Column column : this.columns) {
            int left = this.getX() + column.x();
            int right = left + column.width();
            g.fill(left, top, right, bottom, BOX_FILL);
            g.fill(left, top, left + 1, bottom, BOX_BORDER);
            g.fill(right - 1, top, right, bottom, BOX_BORDER);
            if (column.closeTop()) {
                g.fill(left, top, right, top + 1, BOX_BORDER);
            }
            if (column.closeBottom()) {
                g.fill(left, bottom - 1, right, bottom, BOX_BORDER);
            }
        }
        for (Fill fill : this.fills) {
            GrowthTreeLayout.Rect rect = fill.rect();
            g.fill(this.getX() + rect.x(), this.getY() + rect.y(), this.getX() + rect.right(), this.getY() + rect.bottom(), fill.color());
        }
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(this.textScale);
        for (Label label : this.labels) {
            GrowthTreeLayout.Rect rect = label.rect();
            FormattedCharSequence text = ScaledText.fit(font, label.text(), rect.width(), this.textScale);
            int textX = this.getX() + rect.centerX() - ScaledText.width(font, text, this.textScale) / 2;
            ScaledText.draw(g, font, text, textX, this.getY() + GuiTheme.centeredTextY(rect.y(), rect.height(), lineHeight), label.color(), this.textScale);
        }
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {}
}
