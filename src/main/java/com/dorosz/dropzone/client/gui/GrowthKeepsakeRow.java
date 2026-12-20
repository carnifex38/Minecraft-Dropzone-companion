package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class GrowthKeepsakeRow extends AbstractWidget {
    static final int HEIGHT = 24;
    private static final int SIDE_PADDING = 6;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 6;

    private final ItemStack icon;
    private final GuiText.RowText text;

    GrowthKeepsakeRow(int x, int y, int w, Component label, ItemStack icon) {
        super(x, y, w, HEIGHT, label);
        this.icon = icon;
        Font font = Minecraft.getInstance().font;
        this.text = GuiText.fitRow(font, label, icon.getHoverName(), w - 2 * SIDE_PADDING - ICON_SIZE - ICON_GAP);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
        g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, GuiTheme.ACCENT_COLOR());
        g.renderItem(this.icon, this.getX() + SIDE_PADDING, this.getY() + (this.height - ICON_SIZE) / 2);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        int textX = this.getX() + SIDE_PADDING + ICON_SIZE + ICON_GAP;
        g.drawString(font, this.text.label(), textX, textY, 0xB3FFFFFF, true);
        g.drawString(font, this.text.value(), this.getX() + this.width - SIDE_PADDING - font.width(this.text.value()), textY, 0xFFFFFFFF, true);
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
