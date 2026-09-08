package com.dorosz.dropzone.client.gui;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class ItemSlotCell extends AbstractWidget {
    private static final int ACCENT = 0xFF4FD1A5;
    private static final int REMOVE_MARK = 0xCCE2574C;

    private final ItemStack icon;
    private final Runnable onClick;

    ItemSlotCell(int x, int y, int size, @Nullable Item item, Runnable onClick) {
        super(x, y, size, size, item != null ? item.getDefaultInstance().getHoverName() : Component.translatable("dropzone.widget.item_slot.add"));
        this.icon = item == null ? ItemStack.EMPTY : new ItemStack(item);
        this.onClick = onClick;
        this.setTooltip(Tooltip.create(this.getMessage()));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int boxSize = this.width;
        Font font = Minecraft.getInstance().font;
        if (!this.icon.isEmpty()) {
            int border = this.isHovered ? 0xFFAAAAAA : 0xFF555555;
            g.fill(this.getX(), this.getY(), this.getX() + boxSize, this.getY() + boxSize, border);
            g.fill(this.getX() + 1, this.getY() + 1, this.getX() + boxSize - 1, this.getY() + boxSize - 1, 0xFF1E1E1E);
            int iconX = this.getX() + (boxSize - 16) / 2;
            int iconY = this.getY() + (boxSize - 16) / 2;
            g.renderItem(this.icon, iconX, iconY);
            g.fill(this.getX() + boxSize - 7, this.getY(), this.getX() + boxSize, this.getY() + 7, REMOVE_MARK);
        } else {
            int color = this.isHovered ? ACCENT : 0x66FFFFFF;
            drawDashedBorder(g, this.getX(), this.getY(), boxSize, boxSize, color);
            g.drawCenteredString(font, Component.literal("+"), this.getX() + boxSize / 2, this.getY() + boxSize / 2 - font.lineHeight / 2, color);
        }
    }

    static void drawDashedBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        int dash = 3;
        int step = dash + 2;
        for (int i = 0; i < w; i += step) {
            int len = Math.min(dash, w - i);
            g.fill(x + i, y, x + i + len, y + 1, color);
            g.fill(x + i, y + h - 1, x + i + len, y + h, color);
        }
        for (int i = 0; i < h; i += step) {
            int len = Math.min(dash, h - i);
            g.fill(x, y + i, x + 1, y + i + len, color);
            g.fill(x + w - 1, y + i, x + w, y + i + len, color);
        }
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
