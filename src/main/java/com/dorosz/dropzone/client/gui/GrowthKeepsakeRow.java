package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

final class GrowthKeepsakeRow extends AbstractWidget {
    static final int MIN_HEIGHT = 24;
    private static final int SIDE_PADDING = 6;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 6;

    private final ItemStack icon;
    private final float textScale;
    private final FormattedCharSequence label;
    private final FormattedCharSequence value;

    GrowthKeepsakeRow(int x, int y, int w, float textScale, Component label, ItemStack icon) {
        super(x, y, w, MIN_HEIGHT, label);
        this.icon = icon;
        this.textScale = textScale;
        Font font = Minecraft.getInstance().font;
        int room = w - 2 * SIDE_PADDING - ICON_SIZE - ICON_GAP;
        this.value = ScaledText.fit(font, icon.getHoverName(), room / 2, textScale);
        this.label = ScaledText.fit(font, label, room - ScaledText.width(font, this.value, textScale) - ICON_GAP, textScale);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
        g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, GuiTheme.ACCENT_COLOR());
        g.renderItem(this.icon, this.getX() + SIDE_PADDING, this.getY() + (this.height - ICON_SIZE) / 2);
        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, ScaledText.lineHeight(this.textScale));
        int textX = this.getX() + SIDE_PADDING + ICON_SIZE + ICON_GAP;
        ScaledText.draw(g, font, this.label, textX, textY, 0xB3FFFFFF, this.textScale);
        ScaledText.draw(g, font, this.value, this.getX() + this.width - SIDE_PADDING - ScaledText.width(font, this.value, this.textScale), textY, 0xFFFFFFFF, this.textScale);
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
