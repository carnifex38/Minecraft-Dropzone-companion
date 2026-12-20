package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.growth.view.GrowthTreeLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class GrowthTreeHeader extends AbstractWidget {
    record Entry(GrowthTreeLayout.Rect rect, Component title, List<Component> subtitles, int subtitleColor, List<Component> meters, double fraction) {
        Entry {
            subtitles = List.copyOf(subtitles);
            meters = List.copyOf(meters);
        }
    }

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
            ScaledText.draw(g, font, this.longestThatFits(font, entry.subtitles(), rect.width()), left, y, entry.subtitleColor(), this.textScale);
            y += lineHeight + LINE_GAP;
            ScaledText.draw(g, font, this.longestThatFits(font, entry.meters(), rect.width()), left, y, METER_COLOR, this.textScale);
            y += lineHeight + BAR_GAP;
            g.fill(left, y, left + rect.width(), y + BAR_HEIGHT, BAR_TRACK_COLOR);
            g.fill(left, y, left + (int) Math.round(rect.width() * Math.max(0.0D, Math.min(1.0D, entry.fraction()))), y + BAR_HEIGHT, GuiTheme.ACCENT_COLOR());
        }
    }

    private FormattedCharSequence longestThatFits(Font font, List<Component> candidates, int maxWidth) {
        for (Component candidate : candidates) {
            if (ScaledText.fits(font, candidate, maxWidth, this.textScale)) {
                return candidate.getVisualOrderText();
            }
        }
        return ScaledText.fit(font, candidates.get(candidates.size() - 1), maxWidth, this.textScale);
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
