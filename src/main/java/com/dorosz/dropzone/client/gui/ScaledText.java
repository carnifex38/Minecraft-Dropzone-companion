package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

final class ScaledText {
    private static final float ROUNDING_SLACK = 1.0E-4F;

    private ScaledText() {}

    static float currentScale() {
        return CanvasLayout.textScale((int) Minecraft.getInstance().getWindow().getGuiScale());
    }

    static int lineHeight(float scale) {
        return CanvasLayout.scaledLineHeight(scale);
    }

    static int unitsFor(int width, float scale) {
        return (int) Math.floor(width / scale + ROUNDING_SLACK);
    }

    static int width(Font font, Component text, float scale) {
        return (int) Math.ceil(font.width(text) * scale - ROUNDING_SLACK);
    }

    static int width(Font font, FormattedCharSequence text, float scale) {
        return (int) Math.ceil(font.width(text) * scale - ROUNDING_SLACK);
    }

    static boolean fits(Font font, Component text, int maxWidth, float scale) {
        return font.width(text) <= unitsFor(maxWidth, scale);
    }

    static FormattedCharSequence fit(Font font, Component text, int maxWidth, float scale) {
        return GuiText.fit(font, text, unitsFor(maxWidth, scale));
    }

    static int lineCount(Font font, Component text, int maxWidth, float scale) {
        return font.getSplitter().splitLines(text, unitsFor(maxWidth, scale), Style.EMPTY).size();
    }

    static List<FormattedCharSequence> split(Font font, Component text, int maxWidth, float scale) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (FormattedText line : font.getSplitter().splitLines(text, unitsFor(maxWidth, scale), Style.EMPTY)) {
            lines.add(Language.getInstance().getVisualOrder(line));
        }
        return lines;
    }

    static List<FormattedCharSequence> wrap(Font font, Component text, int maxWidth, float scale, int maxLines) {
        int fontWidth = unitsFor(maxWidth, scale);
        List<FormattedText> lines = new ArrayList<>(font.getSplitter().splitLines(text, fontWidth, Style.EMPTY));
        if (lines.size() > maxLines) {
            lines = new ArrayList<>(lines.subList(0, maxLines));
            FormattedText last = lines.get(maxLines - 1);
            FormattedText head = font.substrByWidth(last, Math.max(0, fontWidth - font.width(GuiText.ELLIPSIS)));
            lines.set(maxLines - 1, FormattedText.composite(head, FormattedText.of(GuiText.ELLIPSIS)));
        }
        List<FormattedCharSequence> visual = new ArrayList<>(lines.size());
        for (FormattedText line : lines) {
            visual.add(Language.getInstance().getVisualOrder(line));
        }
        return visual;
    }

    static void draw(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int color, float scale) {
        if (scale == 1.0F) {
            graphics.drawString(font, text, x, y, color, true);
            return;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, true);
        pose.popPose();
    }
}
