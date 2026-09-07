package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class FieldRow extends AbstractWidget {
    private final Component value;
    private final Runnable onClick;

    public FieldRow(int x, int y, int w, int h, Component label, Component value, Runnable onClick) {
        super(x, y, w, h, label);
        this.value = value;
        this.onClick = onClick;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xB3FFFFFF, true);

        Component arrow = Component.literal(">");
        int arrowWidth = font.width(arrow);
        int arrowX = this.getX() + this.width - 6 - arrowWidth;
        g.drawString(font, arrow, arrowX, textY, 0x80FFFFFF, true);
        int valueWidth = font.width(this.value);
        g.drawString(font, this.value, arrowX - 6 - valueWidth, textY, 0xFFFFFFFF, true);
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
