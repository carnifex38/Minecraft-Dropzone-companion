package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class GrowthTreeLegend extends AbstractWidget {
    private static final int SWATCH = 9;
    private static final int SWATCH_GAP = 4;
    private static final int ITEM_GAP = 10;
    private static final int LINE_GAP = 3;
    private static final int TEXT_COLOR = 0xFF8F8F8F;

    private record Item(GrowthNodeButton.Look look, Component text, int width) {}

    private record Placed(Item item, int x, int y) {}

    private final List<Placed> placed;

    GrowthTreeLegend(int x, int y, int w) {
        super(x, y, w, 0, Component.empty());
        Font font = Minecraft.getInstance().font;
        List<Item> items = new ArrayList<>();
        for (GrowthNodeButton.Look look : List.of(GrowthNodeButton.Look.PICKED, GrowthNodeButton.Look.OPEN, GrowthNodeButton.Look.IDLE, GrowthNodeButton.Look.INACTIVE)) {
            Component text = Component.translatable("dropzone.screen.growth.legend." + look.name().toLowerCase(Locale.ROOT));
            items.add(new Item(look, text, SWATCH + SWATCH_GAP + font.width(text)));
        }
        List<Placed> laidOut = new ArrayList<>();
        int cursorX = 0;
        int cursorY = 0;
        for (Item item : items) {
            if (cursorX > 0 && cursorX + item.width() > w) {
                cursorX = 0;
                cursorY += font.lineHeight + LINE_GAP;
            }
            laidOut.add(new Placed(item, cursorX, cursorY));
            cursorX += item.width() + ITEM_GAP;
        }
        this.placed = List.copyOf(laidOut);
        this.height = cursorY + font.lineHeight;
        this.active = false;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        for (Placed entry : this.placed) {
            int x = this.getX() + entry.x();
            int y = this.getY() + entry.y();
            int swatchY = y + (font.lineHeight - SWATCH) / 2;
            g.fill(x, swatchY, x + SWATCH, swatchY + SWATCH, GrowthNodeButton.fillFor(entry.item().look()));
            GrowthNodeButton.drawBorder(g, x, swatchY, SWATCH, SWATCH, GrowthNodeButton.borderFor(entry.item().look()), GrowthNodeButton.dashed(entry.item().look()));
            g.drawString(font, entry.item().text(), x + SWATCH + SWATCH_GAP, y, TEXT_COLOR, true);
        }
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {}
}
