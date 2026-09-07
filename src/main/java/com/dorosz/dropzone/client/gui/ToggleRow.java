package com.dorosz.dropzone.client.gui;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class ToggleRow extends AbstractWidget {
    private final boolean on;
    private final Consumer<Boolean> onToggle;

    public ToggleRow(int x, int y, int w, int h, Component label, boolean on, Consumer<Boolean> onToggle) {
        super(x, y, w, h, label);
        this.on = on;
        this.onToggle = onToggle;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xD9FFFFFF, true);

        int switchWidth = 26;
        int switchHeight = 12;
        int switchX = this.getX() + this.width - 6 - switchWidth;
        int switchY = this.getY() + (this.height - switchHeight) / 2;
        g.fill(switchX, switchY, switchX + switchWidth, switchY + switchHeight, this.on ? GuiTheme.ACCENT_COLOR() : 0x4DFFFFFF);
        int knobSize = switchHeight - 4;
        int knobX = this.on ? switchX + switchWidth - knobSize - 2 : switchX + 2;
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
