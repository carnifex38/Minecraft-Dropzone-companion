package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class DropdownOptionRow extends AbstractWidget {
    private static final int LEFT_PADDING = 8;
    private static final int RIGHT_PADDING = 6;

    private final boolean current;
    private final Runnable onClick;
    private final FormattedCharSequence label;

    public DropdownOptionRow(int x, int y, int w, int h, Component label, boolean current, Runnable onClick) {
        super(x, y, w, h, label);
        this.current = current;
        this.onClick = onClick;
        Font font = Minecraft.getInstance().font;
        int labelSpace = w - LEFT_PADDING - RIGHT_PADDING;
        this.label = GuiText.fit(font, label, labelSpace);
        if (!GuiText.fits(font, label, labelSpace)) {
            this.setTooltip(Tooltip.create(label));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int bg = this.current ? 0x334FD1A5 : (this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
        if (this.current) {
            g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, GuiTheme.ACCENT_COLOR());
        }
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        g.drawString(font, this.label, this.getX() + LEFT_PADDING, textY, this.current ? 0xFFFFFFFF : 0xD9FFFFFF, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.onClick.run();
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
