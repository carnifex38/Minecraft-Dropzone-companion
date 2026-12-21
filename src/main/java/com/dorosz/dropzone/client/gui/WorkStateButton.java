package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class WorkStateButton extends AbstractButton {
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int TEXT_SIDE_PADDING = 6;
    private static final int FOCUS_BORDER = 0xFFFFFFFF;

    private final Runnable onPress;
    private boolean working;

    WorkStateButton(int x, int y, int w, int h, Runnable onPress) {
        super(x, y, w, h, Component.empty());
        this.onPress = onPress;
    }

    void show(boolean working, Component label) {
        this.working = working;
        this.setMessage(label);
    }

    boolean isWorking() {
        return this.working;
    }

    @Override
    public void onPress() {
        this.onPress.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = this.getX();
        int top = this.getY();
        int right = left + this.width;
        int bottom = top + this.height;
        g.fill(left, top, right, bottom, WorkStatePalette.fill(this.working, this.isHoveredOrFocused()));
        GuiTheme.drawPanelBorder(g, left, top, right, bottom, this.isFocused() ? FOCUS_BORDER : WorkStatePalette.border(this.working));

        Font font = Minecraft.getInstance().font;
        FormattedCharSequence label = GuiText.fit(font, this.getMessage(), this.width - TEXT_SIDE_PADDING * 2);
        int labelWidth = font.width(label);
        g.drawString(font, label, left + (this.width - labelWidth) / 2, GuiTheme.centeredTextY(top, this.height, font.lineHeight), TEXT_COLOR, true);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
