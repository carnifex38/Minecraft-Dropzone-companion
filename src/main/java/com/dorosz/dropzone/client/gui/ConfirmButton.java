package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class ConfirmButton extends AbstractWidget {
    private final boolean armed;
    private final Runnable onClick;

    public ConfirmButton(int x, int y, int w, int h, Component label, boolean armed, Runnable onClick) {
        super(x, y, w, h, label);
        this.armed = armed;
        this.onClick = onClick;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int bg = this.armed
                ? (this.isHovered ? 0xFFEB6656 : GuiTheme.DANGER_COLOR())
                : (this.isHovered ? 0xFFA0A0A0 : 0xFF8B8B8B);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
        Font font = Minecraft.getInstance().font;
        g.drawCenteredString(font, this.getMessage(), this.getX() + this.width / 2, GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight), 0xFFFFFFFF);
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
