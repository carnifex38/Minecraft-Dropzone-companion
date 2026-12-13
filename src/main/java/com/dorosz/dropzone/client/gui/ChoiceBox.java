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

public final class ChoiceBox extends AbstractWidget {
    static final int MAX_SUBTITLE_LINES = 2;

    private static final int FILL_COLOR = 0x55000000;
    private static final int BORDER_COLOR = 0x40FFFFFF;
    private static final int SUBTITLE_COLOR = 0x99FFFFFF;

    private final float textScale;
    private final int reservedSubtitleLines;
    private final FormattedCharSequence label;
    private final List<FormattedCharSequence> subtitleLines;

    public ChoiceBox(int x, int y, int w, int h, Component label, Component subtitle, int reservedSubtitleLines, float textScale) {
        super(x, y, w, h, label);
        this.textScale = textScale;
        this.reservedSubtitleLines = reservedSubtitleLines;
        Font font = Minecraft.getInstance().font;
        this.label = ScaledText.fit(font, label, w, textScale);
        this.subtitleLines = ScaledText.wrap(font, subtitle, w, textScale, reservedSubtitleLines);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(this.textScale);
        ScaledText.draw(g, font, this.label, this.getX(), this.getY(), GuiTheme.ACCENT_COLOR(), this.textScale);
        int subtitleY = this.getY() + lineHeight + CanvasLayout.CHOICE_HEADING_LINE_GAP;
        for (FormattedCharSequence line : this.subtitleLines) {
            ScaledText.draw(g, font, line, this.getX(), subtitleY, SUBTITLE_COLOR, this.textScale);
            subtitleY += lineHeight;
        }
        int boxTop = this.getY() + CanvasLayout.choiceBoxHeadingHeight(lineHeight, this.reservedSubtitleLines);
        int boxBottom = this.getY() + this.height;
        g.fill(this.getX(), boxTop, this.getX() + this.width, boxBottom, FILL_COLOR);
        GuiTheme.drawPanelBorder(g, this.getX(), boxTop, this.getX() + this.width, boxBottom, BORDER_COLOR);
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
