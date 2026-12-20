package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class GrowthMeterBar extends AbstractWidget {
    static final int HEIGHT = 26;
    private static final int SIDE_PADDING = 6;
    private static final int BAR_HEIGHT = 4;
    private static final int BAR_BOTTOM_PADDING = 4;

    private final GuiText.RowText text;
    private final double fraction;

    GrowthMeterBar(int x, int y, int w, Component label, Component value, double fraction) {
        super(x, y, w, HEIGHT, label);
        this.text = GuiText.fitRow(Minecraft.getInstance().font, label, value, w - 2 * SIDE_PADDING);
        this.fraction = Math.max(0.0D, Math.min(1.0D, fraction));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int textY = this.getY() + 4;
        g.drawString(font, this.text.label(), this.getX() + SIDE_PADDING, textY, 0xB3FFFFFF, true);
        g.drawString(font, this.text.value(), this.getX() + this.width - SIDE_PADDING - font.width(this.text.value()), textY, 0xFFFFFFFF, true);

        int barX = this.getX() + SIDE_PADDING;
        int barWidth = this.width - 2 * SIDE_PADDING;
        int barY = this.getY() + this.height - BAR_HEIGHT - BAR_BOTTOM_PADDING;
        g.fill(barX, barY, barX + barWidth, barY + BAR_HEIGHT, 0x33FFFFFF);
        g.fill(barX, barY, barX + (int) Math.round(barWidth * this.fraction), barY + BAR_HEIGHT, GuiTheme.ACCENT_COLOR());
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
