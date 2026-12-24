package com.dorosz.dropzone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class SparringOptionRow extends AbstractButton {
    private static final int FILL = 0x14FFFFFF;
    private static final int HOVERED_FILL = 0x24FFFFFF;
    private static final int LOCKED_FILL = 0x0AFFFFFF;
    private static final int LABEL_COLOR = 0xD9FFFFFF;
    private static final int LOCKED_COLOR = 0xFF707070;
    private static final int FOCUS_BORDER = 0xFFFFFFFF;
    private static final int SIDE_PADDING = 4;
    private static final int LABEL_VALUE_GAP = 4;

    private final Component label;
    private final Runnable onPress;
    private Component value = Component.empty();

    SparringOptionRow(SparringBellLayout.Rect bounds, Component label, Runnable onPress) {
        super(bounds.left(), bounds.top(), bounds.width(), bounds.height(), label);
        this.label = label;
        this.onPress = onPress;
    }

    void showValue(Component value) {
        this.value = value;
        this.setMessage(CommonComponents.optionNameValue(this.label, value));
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
        guiGraphics.fill(left, top, right, bottom, !this.active ? LOCKED_FILL : this.isHoveredOrFocused() ? HOVERED_FILL : FILL);
        if (this.isFocused()) {
            GuiTheme.drawPanelBorder(guiGraphics, left, top, right, bottom, FOCUS_BORDER);
        }
        Font font = Minecraft.getInstance().font;
        float scale = ScaledText.currentScale();
        int textY = GuiTheme.centeredTextY(top, this.height, ScaledText.lineHeight(scale));
        int room = Math.max(0, this.width - 2 * SIDE_PADDING);
        int valueWidth = Math.min(room, ScaledText.width(font, this.value, scale));
        if (valueWidth > 0) {
            ScaledText.draw(guiGraphics, font, ScaledText.fit(font, this.value, room, scale), right - SIDE_PADDING - valueWidth, textY,
                    this.active ? GuiTheme.ACCENT_COLOR() : LOCKED_COLOR, scale);
        }
        int labelRoom = valueWidth > 0 ? room - valueWidth - LABEL_VALUE_GAP : room;
        if (labelRoom > 0) {
            ScaledText.draw(guiGraphics, font, ScaledText.fit(font, this.label, labelRoom, scale), left + SIDE_PADDING, textY,
                    this.active ? LABEL_COLOR : LOCKED_COLOR, scale);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
