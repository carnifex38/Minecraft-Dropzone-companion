package com.dorosz.dropzone.client.gui;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class GiftPreferenceRow extends AbstractWidget {
    public record Chip(Item icon, Component label) {
    }

    private static final ResourceLocation HEART_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final int ICON_SIZE = 16;
    private static final int MARK_SIZE = 9;
    private static final int CHIP_GAP = 16;
    private static final int LEFT_PADDING = 8;
    private static final int DIVIDER_ADVANCE = 9;
    private static final int ICON_GAP = 4;
    private static final int MARK_GAP = 6;
    private static final int DIVIDER_COLOR = 0x40FFFFFF;
    private static final int DISLIKE_MARK_COLOR = GuiTheme.DANGER_COLOR();

    private final List<Chip> chips;
    private final boolean positive;
    private final boolean showLabels;

    public GiftPreferenceRow(int x, int y, int w, int h, List<Chip> chips, boolean positive) {
        super(x, y, w, h, Component.empty());
        this.chips = chips;
        this.positive = positive;
        Font font = Minecraft.getInstance().font;
        this.showLabels = labelledWidth(font, chips) <= w - LEFT_PADDING;
        if (!this.showLabels) {
            this.setTooltip(Tooltip.create(ComponentUtils.formatList(chips, Chip::label)));
        }
    }

    private static int labelledWidth(Font font, List<Chip> chips) {
        int width = LEFT_PADDING;
        for (int i = 0; i < chips.size(); i++) {
            width += (i > 0 ? DIVIDER_ADVANCE : 0) + ICON_SIZE + ICON_GAP + font.width(chips.get(i).label()) + MARK_GAP + MARK_SIZE;
            if (i < chips.size() - 1) {
                width += CHIP_GAP;
            }
        }
        return width;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
        Font font = Minecraft.getInstance().font;
        int centerY = this.getY() + this.height / 2;
        int cursorX = this.getX() + LEFT_PADDING;
        for (int i = 0; i < this.chips.size(); i++) {
            Chip chip = this.chips.get(i);
            if (i > 0) {
                g.fill(cursorX, this.getY() + 4, cursorX + 1, this.getY() + this.height - 4, DIVIDER_COLOR);
                cursorX += DIVIDER_ADVANCE;
            }
            g.renderItem(new ItemStack(chip.icon()), cursorX, centerY - ICON_SIZE / 2);
            cursorX += ICON_SIZE + ICON_GAP;
            if (this.showLabels) {
                int textY = GuiTheme.centeredTextY(this.getY(), this.height, font.lineHeight);
                g.drawString(font, chip.label(), cursorX, textY, 0xD9FFFFFF, true);
                cursorX += font.width(chip.label()) + MARK_GAP;
            }
            if (this.positive) {
                g.blitSprite(HEART_SPRITE, cursorX, centerY - MARK_SIZE / 2, MARK_SIZE, MARK_SIZE);
            } else {
                drawCross(g, cursorX, centerY - MARK_SIZE / 2, MARK_SIZE, DISLIKE_MARK_COLOR);
            }
            cursorX += MARK_SIZE + CHIP_GAP;
        }
    }

    private static void drawCross(GuiGraphics g, int x, int y, int size, int color) {
        for (int i = 0; i < size - 1; i++) {
            g.fill(x + i, y + i, x + i + 2, y + i + 2, color);
            g.fill(x + size - 2 - i, y + i, x + size - i, y + i + 2, color);
        }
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
