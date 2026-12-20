package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.growth.view.GrowthTreeLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class GrowthTreeHeader extends AbstractWidget {
    record Entry(GrowthTreeLayout.Rect rect, Component title, Component subtitle, int subtitleColor, Component meter, double fraction) {}

    private static final int LINE_GAP = 1;
    private static final int BAR_GAP = 2;
    private static final int BAR_HEIGHT = 3;
    private static final int BOX_GAP = 3;
    private static final int METER_COLOR = 0xFFE6E6E6;
    private static final int BAR_TRACK_COLOR = 0x33FFFFFF;

    private final List<Entry> entries;
    private final float textScale;

    GrowthTreeHeader(int x, int y, int w, float textScale, List<Entry> entries) {
        super(x, y, w, heightFor(textScale), Component.empty());
        this.entries = List.copyOf(entries);
        this.textScale = textScale;
        this.active = false;
    }

    static int heightFor(float textScale) {
        return 3 * ScaledText.lineHeight(textScale) + 2 * LINE_GAP + BAR_GAP + BAR_HEIGHT + BOX_GAP;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(this.textScale);
        for (Entry entry : this.entries) {
            GrowthTreeLayout.Rect rect = entry.rect();
            int left = this.getX() + rect.x();
            int y = this.getY();
            ScaledText.draw(g, font, ScaledText.fit(font, entry.title(), rect.width(), this.textScale), left, y, GuiTheme.ACCENT_COLOR(), this.textScale);
            y += lineHeight + LINE_GAP;
            ScaledText.draw(g, font, ScaledText.fit(font, entry.subtitle(), rect.width(), this.textScale), left, y, entry.subtitleColor(), this.textScale);
            y += lineHeight + LINE_GAP;
            ScaledText.draw(g, font, ScaledText.fit(font, entry.meter(), rect.width(), this.textScale), left, y, METER_COLOR, this.textScale);
            y += lineHeight + BAR_GAP;
            g.fill(left, y, left + rect.width(), y + BAR_HEIGHT, BAR_TRACK_COLOR);
            g.fill(left, y, left + (int) Math.round(rect.width() * Math.max(0.0D, Math.min(1.0D, entry.fraction()))), y + BAR_HEIGHT, GuiTheme.ACCENT_COLOR());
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
