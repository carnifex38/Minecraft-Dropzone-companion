package com.dorosz.dropzone.client.gui;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class ToggleRow extends AbstractWidget {
    private static final int SIDE_PADDING = CanvasLayout.TOGGLE_SIDE_PADDING;
    private static final int SWITCH_WIDTH = CanvasLayout.TOGGLE_SWITCH_WIDTH;
    private static final int SWITCH_HEIGHT = 12;

    private final boolean on;
    private final Consumer<Boolean> onToggle;
    private final FormattedCharSequence label;

    public ToggleRow(int x, int y, int w, int h, Component label, boolean on, Consumer<Boolean> onToggle) {
        super(x, y, w, h, label);
        this.on = on;
        this.onToggle = onToggle;
        Font font = Minecraft.getInstance().font;
        int labelSpace = CanvasLayout.toggleLabelSpace(w);
        this.label = GuiText.fit(font, label, labelSpace);
        if (!GuiText.fits(font, label, labelSpace)) {
            this.setTooltip(Tooltip.create(label));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        g.drawString(font, this.label, this.getX() + SIDE_PADDING, textY, 0xD9FFFFFF, true);

        int switchX = this.getX() + this.width - SIDE_PADDING - SWITCH_WIDTH;
        int switchY = this.getY() + (this.height - SWITCH_HEIGHT) / 2;
        g.fill(switchX, switchY, switchX + SWITCH_WIDTH, switchY + SWITCH_HEIGHT, this.on ? GuiTheme.ACCENT_COLOR() : 0x4DFFFFFF);
        int knobSize = SWITCH_HEIGHT - 4;
        int knobX = this.on ? switchX + SWITCH_WIDTH - knobSize - 2 : switchX + 2;
        g.fill(knobX, switchY + 2, knobX + knobSize, switchY + 2 + knobSize, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.onToggle.accept(!this.on);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
