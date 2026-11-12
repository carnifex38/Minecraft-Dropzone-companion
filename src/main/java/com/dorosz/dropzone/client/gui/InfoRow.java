package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class InfoRow extends AbstractWidget {
    private static final int SIDE_PADDING = 6;

    private final int valueColor;
    private final GuiText.RowText text;

    public InfoRow(int x, int y, int w, int h, Component label, Component value, int valueColor) {
        super(x, y, w, h, label);
        this.valueColor = valueColor;
        Font font = Minecraft.getInstance().font;
        this.text = GuiText.fitRow(font, label, value, w - 2 * SIDE_PADDING);
        if (this.text.clipped()) {
            this.setTooltip(Tooltip.create(Component.translatable("options.generic_value", label, value)));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        g.drawString(font, this.text.label(), this.getX() + SIDE_PADDING, textY, 0xB3FFFFFF, true);
        g.drawString(font, this.text.value(), this.getX() + this.width - SIDE_PADDING - font.width(this.text.value()), textY, this.valueColor, true);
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
