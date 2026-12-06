package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.ACCENT_COLOR;
import static com.dorosz.dropzone.client.gui.GuiTheme.centeredTextY;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class WorkSiteGuideListRow extends AbstractWidget {
    private static final int ICON_INSET = 4;
    private static final int LABEL_OFFSET = ICON_INSET + 18;
    private static final int RIGHT_PADDING = 6;

    private final ItemStack icon;
    private final boolean active;
    private final Runnable onSelect;
    private final FormattedCharSequence label;
    private final boolean labelClipped;

    WorkSiteGuideListRow(int x, int y, int w, int h, Component label, Item icon, boolean active, Runnable onSelect) {
        super(x, y, w, h, label);
        this.icon = new ItemStack(icon);
        this.active = active;
        this.onSelect = onSelect;
        Font font = Minecraft.getInstance().font;
        int labelSpace = w - LABEL_OFFSET - RIGHT_PADDING;
        this.label = GuiText.fit(font, label, labelSpace);
        this.labelClipped = !GuiText.fits(font, label, labelSpace);
    }

    boolean isLabelClipped() {
        return this.labelClipped;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int background;
        int border;
        if (this.active) {
            background = 0x334FD1A5;
            border = ACCENT_COLOR();
        } else {
            background = this.isHovered ? 0x1FFFFFFF : 0x14FFFFFF;
            border = 0x33FFFFFF;
        }
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, background);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
        g.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);

        g.renderItem(this.icon, this.getX() + ICON_INSET, this.getY() + (this.height - 16) / 2);

        Font font = Minecraft.getInstance().font;
        g.drawString(font, this.label, this.getX() + LABEL_OFFSET, centeredTextY(this.getY(), this.height, font.lineHeight), ACCENT_COLOR(), false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.onSelect.run();
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
