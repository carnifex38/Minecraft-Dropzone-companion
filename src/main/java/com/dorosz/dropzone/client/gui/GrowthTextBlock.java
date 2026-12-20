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

final class GrowthTextBlock extends AbstractWidget {
    private static final int TITLE_GAP = 2;
    private static final int BODY_COLOR = 0x99FFFFFF;

    private final float textScale;
    private final int lineHeight;
    private final FormattedCharSequence title;
    private final List<FormattedCharSequence> body;

    GrowthTextBlock(int x, int y, int w, float textScale, Component title, Component body) {
        super(x, y, w, heightFor(w, textScale, title, body), title);
        Font font = Minecraft.getInstance().font;
        this.textScale = textScale;
        this.lineHeight = ScaledText.lineHeight(textScale);
        this.title = title.getString().isEmpty() ? FormattedCharSequence.EMPTY : ScaledText.fit(font, title, w, textScale);
        this.body = body.getString().isEmpty() ? List.of() : ScaledText.split(font, body, w, textScale);
        this.active = false;
    }

    static int heightFor(int w, float textScale, Component title, Component body) {
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(textScale);
        int height = 0;
        if (!title.getString().isEmpty()) {
            height += lineHeight;
            if (!body.getString().isEmpty()) {
                height += TITLE_GAP;
            }
        }
        if (!body.getString().isEmpty()) {
            height += ScaledText.split(font, body, w, textScale).size() * lineHeight;
        }
        return height;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int lineY = this.getY();
        if (this.title != FormattedCharSequence.EMPTY) {
            ScaledText.draw(g, font, this.title, this.getX(), lineY, GuiTheme.ACCENT_COLOR(), this.textScale);
            lineY += this.lineHeight + TITLE_GAP;
        }
        for (FormattedCharSequence line : this.body) {
            ScaledText.draw(g, font, line, this.getX(), lineY, BODY_COLOR, this.textScale);
            lineY += this.lineHeight;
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
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
