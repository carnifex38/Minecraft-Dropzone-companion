package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.growth.view.GrowthTreeLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class GrowthTreeHeader extends AbstractWidget {
    record Entry(GrowthTreeLayout.Rect rect, Component title, Component subtitle, int subtitleColor) {}

    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int RULE_COLOR = 0x33FFFFFF;

    private final List<Entry> entries;

    GrowthTreeHeader(int x, int y, int w, List<Entry> entries) {
        super(x, y, w, GrowthTreeLayout.HEADER_HEIGHT, Component.empty());
        this.entries = List.copyOf(entries);
        this.active = false;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        for (Entry entry : this.entries) {
            GrowthTreeLayout.Rect rect = entry.rect();
            int centerX = this.getX() + rect.centerX();
            GuiText.drawCentered(g, font, entry.title(), centerX, this.getY() + 2, rect.width(), TITLE_COLOR);
            GuiText.drawCentered(g, font, entry.subtitle(), centerX, this.getY() + 2 + font.lineHeight + 1, rect.width(), entry.subtitleColor());
        }
        g.fill(this.getX(), this.getY() + this.height - 2, this.getX() + this.width, this.getY() + this.height - 1, RULE_COLOR);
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
