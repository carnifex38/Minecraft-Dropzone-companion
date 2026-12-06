package com.dorosz.dropzone.client.gui;

import java.util.List;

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

final class GuideStepRow extends AbstractWidget {
    private static final int SLOT_SIZE = 18;
    private static final int SLOT_BORDER = 0xFF555555;
    private static final int SLOT_FILL = 0xFF1E1E1E;
    private static final int TEXT_OFFSET = SLOT_SIZE + 6;
    private static final int TEXT_COLOR = 0xB3FFFFFF;

    private final ItemStack icon;
    private final List<FormattedCharSequence> lines;

    GuideStepRow(int x, int y, int w, Item icon, Component text) {
        super(x, y, w, heightFor(text, w), text);
        this.icon = new ItemStack(icon);
        this.lines = Minecraft.getInstance().font.split(text, textWidth(w));
    }

    private static int textWidth(int rowWidth) {
        return Math.max(1, rowWidth - TEXT_OFFSET);
    }

    private static int heightFor(Component text, int rowWidth) {
        Font font = Minecraft.getInstance().font;
        int lineCount = Math.max(1, font.split(text, textWidth(rowWidth)).size());
        return Math.max(SLOT_SIZE, lineCount * font.lineHeight + 2);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.getX(), this.getY(), this.getX() + SLOT_SIZE, this.getY() + SLOT_SIZE, SLOT_BORDER);
        g.fill(this.getX() + 1, this.getY() + 1, this.getX() + SLOT_SIZE - 1, this.getY() + SLOT_SIZE - 1, SLOT_FILL);
        g.renderItem(this.icon, this.getX() + 1, this.getY() + 1);

        Font font = Minecraft.getInstance().font;
        int lineY = this.getY() + (this.height - this.lines.size() * font.lineHeight) / 2;
        for (FormattedCharSequence line : this.lines) {
            g.drawString(font, line, this.getX() + TEXT_OFFSET, lineY, TEXT_COLOR, true);
            lineY += font.lineHeight;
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
