package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class SparringActionButton extends AbstractButton {
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int UNAVAILABLE_TEXT_COLOR = 0xFF8A8A8A;
    private static final int FOCUS_BORDER = 0xFFFFFFFF;
    private static final int TEXT_SIDE_PADDING = 4;

    private final Runnable onPress;
    private SparringRingTone tone;

    SparringActionButton(SparringBellLayout.Rect bounds, Component label, SparringRingTone tone, Runnable onPress) {
        super(bounds.left(), bounds.top(), bounds.width(), bounds.height(), label);
        this.tone = tone;
        this.onPress = onPress;
    }

    void show(Component label, SparringRingTone tone) {
        this.setMessage(label);
        this.tone = tone;
    }

    @Override
    public void onPress() {
        this.onPress.run();
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int left = this.getX();
        int top = this.getY();
        int right = left + this.width;
        int bottom = top + this.height;
        guiGraphics.fill(left, top, right, bottom, this.tone.fill(this.active && this.isHoveredOrFocused()));
        GuiTheme.drawPanelBorder(guiGraphics, left, top, right, bottom, this.isFocused() ? FOCUS_BORDER : this.tone.border());
        Font font = Minecraft.getInstance().font;
        float scale = ScaledText.currentScale();
        int room = Math.max(0, this.width - 2 * TEXT_SIDE_PADDING);
        int textWidth = Math.min(room, ScaledText.width(font, this.getMessage(), scale));
        ScaledText.draw(guiGraphics, font, ScaledText.fit(font, this.getMessage(), room, scale), left + (this.width - textWidth) / 2,
                GuiTheme.centeredTextY(top, this.height, ScaledText.lineHeight(scale)), this.active ? TEXT_COLOR : UNAVAILABLE_TEXT_COLOR, scale);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
