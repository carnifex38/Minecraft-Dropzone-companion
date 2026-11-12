package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class FieldRow extends AbstractWidget {
    private static final Component ARROW = Component.literal(">");
    private static final int SIDE_PADDING = 6;

    private final Runnable onClick;
    private final GuiText.RowText text;
    private final int arrowWidth;

    public FieldRow(int x, int y, int w, int h, Component label, Component value, Runnable onClick) {
        super(x, y, w, h, label);
        this.onClick = onClick;
        Font font = Minecraft.getInstance().font;
        this.arrowWidth = font.width(ARROW);
        this.text = GuiText.fitRow(font, label, value, w - 3 * SIDE_PADDING - this.arrowWidth);
        if (this.text.clipped()) {
            this.setTooltip(Tooltip.create(Component.translatable("options.generic_value", label, value)));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        g.drawString(font, this.text.label(), this.getX() + SIDE_PADDING, textY, 0xB3FFFFFF, true);

        int arrowX = this.getX() + this.width - SIDE_PADDING - this.arrowWidth;
        g.drawString(font, ARROW, arrowX, textY, 0x80FFFFFF, true);
        g.drawString(font, this.text.value(), arrowX - SIDE_PADDING - font.width(this.text.value()), textY, 0xFFFFFFFF, true);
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
