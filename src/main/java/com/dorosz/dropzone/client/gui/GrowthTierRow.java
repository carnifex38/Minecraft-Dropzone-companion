package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.growth.view.GrowthTreeView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class GrowthTierRow extends AbstractWidget {
    static final int HEIGHT = 22;
    private static final int SIDE_PADDING = 6;
    private static final int WAITING_COLOR = 0xFFF2C94C;
    private static final int PICKED_VALUE_COLOR = 0xFFFFFFFF;
    private static final int DIM_COLOR = 0x80FFFFFF;

    private final GrowthTreeView.TierState state;
    private final boolean expanded;
    private final boolean clickable;
    private final Runnable onClick;
    private final GuiText.RowText text;

    GrowthTierRow(int x, int y, int w, Component label, Component value, GrowthTreeView.TierState state, boolean expanded, boolean clickable, Runnable onClick) {
        super(x, y, w, HEIGHT, label);
        this.state = state;
        this.expanded = expanded;
        this.clickable = clickable;
        this.onClick = onClick;
        this.text = GuiText.fitRow(Minecraft.getInstance().font, label, value, w - 3 * SIDE_PADDING - Minecraft.getInstance().font.width(chevron(expanded)));
    }

    private static String chevron(boolean expanded) {
        return expanded ? "v" : ">";
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int background = this.clickable && this.isHovered ? 0x26FFFFFF : 0x14FFFFFF;
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, background);
        int stripColor = switch (this.state) {
            case PICKED -> GuiTheme.ACCENT_COLOR();
            case WAITING -> WAITING_COLOR;
            default -> 0x33FFFFFF;
        };
        g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, stripColor);

        Font font = Minecraft.getInstance().font;
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
        int textX = this.getX() + SIDE_PADDING;
        if (this.clickable) {
            g.drawString(font, chevron(this.expanded), textX, textY, 0xB3FFFFFF, true);
            textX += font.width(chevron(this.expanded)) + SIDE_PADDING;
        }
        boolean dim = this.state == GrowthTreeView.TierState.LOCKED || this.state == GrowthTreeView.TierState.QUEUED || this.state == GrowthTreeView.TierState.HIDDEN;
        g.drawString(font, this.text.label(), textX, textY, dim ? DIM_COLOR : 0xB3FFFFFF, true);
        int valueColor = switch (this.state) {
            case PICKED -> PICKED_VALUE_COLOR;
            case WAITING -> WAITING_COLOR;
            default -> DIM_COLOR;
        };
        g.drawString(font, this.text.value(), this.getX() + this.width - SIDE_PADDING - font.width(this.text.value()), textY, valueColor, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.clickable || !this.isMouseOver(mouseX, mouseY)) {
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
