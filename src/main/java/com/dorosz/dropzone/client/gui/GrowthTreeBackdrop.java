package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.growth.view.GrowthTreeLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class GrowthTreeBackdrop extends AbstractWidget {
    record Fill(GrowthTreeLayout.Rect rect, int color) {}

    record Label(GrowthTreeLayout.Rect rect, Component text, int color) {}

    private final List<Fill> fills;
    private final List<Label> labels;

    GrowthTreeBackdrop(int x, int y, int w, int h, List<Fill> fills, List<Label> labels) {
        super(x, y, w, h, Component.empty());
        this.fills = List.copyOf(fills);
        this.labels = List.copyOf(labels);
        this.active = false;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (Fill fill : this.fills) {
            GrowthTreeLayout.Rect rect = fill.rect();
            g.fill(this.getX() + rect.x(), this.getY() + rect.y(), this.getX() + rect.right(), this.getY() + rect.bottom(), fill.color());
        }
        Font font = Minecraft.getInstance().font;
        for (Label label : this.labels) {
            GrowthTreeLayout.Rect rect = label.rect();
            GuiText.drawCentered(g, font, label.text(), this.getX() + rect.centerX(), this.getY() + GuiTheme.centeredTextY(rect.y(), rect.height(), font.lineHeight), rect.width(), label.color());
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
