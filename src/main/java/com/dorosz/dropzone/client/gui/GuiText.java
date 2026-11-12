package com.dorosz.dropzone.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

final class GuiText {
    private GuiText() {}

    static final String ELLIPSIS = "...";
    static final int ROW_TEXT_GAP = 6;
    static final int MIN_LABEL_WIDTH = 28;

    record RowText(FormattedCharSequence label, FormattedCharSequence value, boolean clipped) {}

    static boolean fits(Font font, Component text, int maxWidth) {
        return font.width(text) <= maxWidth;
    }

    static FormattedCharSequence fit(Font font, Component text, int maxWidth) {
        if (fits(font, text, maxWidth)) {
            return text.getVisualOrderText();
        }
        int headWidth = Math.max(0, maxWidth - font.width(ELLIPSIS));
        FormattedText head = font.substrByWidth(text, headWidth);
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, FormattedText.of(ELLIPSIS)));
    }

    static Component clip(Font font, Component text, int maxWidth) {
        if (fits(font, text, maxWidth)) {
            return text;
        }
        int headWidth = Math.max(0, maxWidth - font.width(ELLIPSIS));
        return Component.literal(font.plainSubstrByWidth(text.getString(), headWidth) + ELLIPSIS);
    }

    static RowText fitRow(Font font, Component label, Component value, int space) {
        int labelWidth = font.width(label);
        int valueWidth = font.width(value);
        if (labelWidth + ROW_TEXT_GAP + valueWidth <= space) {
            return new RowText(label.getVisualOrderText(), value.getVisualOrderText(), false);
        }
        int labelBudget = Math.max(Math.min(labelWidth, MIN_LABEL_WIDTH), space - ROW_TEXT_GAP - valueWidth);
        int valueBudget = Math.max(0, space - ROW_TEXT_GAP - Math.min(labelWidth, labelBudget));
        return new RowText(fit(font, label, labelBudget), fit(font, value, valueBudget), true);
    }

    static void drawCentered(GuiGraphics graphics, Font font, Component text, int centerX, int y, int maxWidth, int color) {
        FormattedCharSequence line = fit(font, text, maxWidth);
        graphics.drawString(font, line, centerX - font.width(line) / 2, y, color);
    }
}
