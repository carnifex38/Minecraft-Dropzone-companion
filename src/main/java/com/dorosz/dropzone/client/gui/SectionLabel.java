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

public final class SectionLabel extends AbstractWidget {
    private final FormattedCharSequence text;

    public SectionLabel(int x, int y, int w, Component text) {
        super(x, y, w, 10, text);
        Font font = Minecraft.getInstance().font;
        this.text = GuiText.fit(font, text, w);
        if (!GuiText.fits(font, text, w)) {
            this.setTooltip(Tooltip.create(text));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.drawString(Minecraft.getInstance().font, this.text, this.getX(), this.getY(), 0xB3FFFFFF, true);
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
