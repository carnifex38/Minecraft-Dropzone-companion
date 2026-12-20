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
    private static final int MIN_SWATCH = 6;
    private static final int SWATCH_GAP = 4;
    private static final int ITEM_GAP = 10;
    private static final int LINE_GAP = 3;
    private static final int TEXT_COLOR = 0xFF8F8F8F;

    private record Item(GrowthNodeButton.Look look, Component text, int width) {}

    private record Placed(Item item, int x, int y) {}

    private final List<Placed> placed;
    private final float textScale;
    private final int swatch;

    GrowthTreeLegend(int x, int y, int w, float textScale) {
        super(x, y, w, 0, Component.empty());
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(textScale);
        this.textScale = textScale;
        this.swatch = Math.max(MIN_SWATCH, lineHeight);
        List<Item> items = new ArrayList<>();
        for (GrowthNodeButton.Look look : List.of(GrowthNodeButton.Look.PICKED, GrowthNodeButton.Look.OPEN)) {
            Component text = Component.translatable("dropzone.screen.growth.legend." + look.name().toLowerCase(Locale.ROOT));
            items.add(new Item(look, text, this.swatch + SWATCH_GAP + ScaledText.width(font, text, textScale)));
        }
        List<Placed> laidOut = new ArrayList<>();
        int cursorX = 0;
        int cursorY = 0;
        for (Item item : items) {
            if (cursorX > 0 && cursorX + item.width() > w) {
                cursorX = 0;
                cursorY += lineHeight + LINE_GAP;
            }
            laidOut.add(new Placed(item, cursorX, cursorY));
            cursorX += item.width() + ITEM_GAP;
        }
        this.placed = List.copyOf(laidOut);
        this.height = cursorY + lineHeight;
        this.active = false;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(this.textScale);
        for (Placed entry : this.placed) {
            int x = this.getX() + entry.x();
            int y = this.getY() + entry.y();
            int swatchY = y + (lineHeight - this.swatch) / 2;
            g.fill(x, swatchY, x + this.swatch, swatchY + this.swatch, GrowthNodeButton.fillFor(entry.item().look()));
            GrowthNodeButton.drawBorder(g, x, swatchY, this.swatch, this.swatch, GrowthNodeButton.borderFor(entry.item().look()), GrowthNodeButton.dashed(entry.item().look()));
            ScaledText.draw(g, font, entry.item().text().getVisualOrderText(), x + this.swatch + SWATCH_GAP, y, TEXT_COLOR, this.textScale);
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
