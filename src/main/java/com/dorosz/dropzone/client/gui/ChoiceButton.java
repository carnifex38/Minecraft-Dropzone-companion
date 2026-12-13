package com.dorosz.dropzone.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class ChoiceButton extends AbstractWidget {
    private static final int LEFT_PADDING = 6;
    private static final int RIGHT_PADDING = 4;
    private static final int CHECK_PIXELS_WIDE = 6;
    private static final int CHECK_PIXELS_HIGH = 5;
    private static final int CHECK_GAP = 4;
    private static final int[][] CHECK_PIXELS = {{0, 3}, {1, 4}, {2, 3}, {3, 2}, {4, 1}, {5, 0}};

    private final boolean selected;
    private final boolean showsCheck;
    private final boolean pickable;
    private final Runnable onPick;
    private final float textScale;
    private final FormattedCharSequence label;

    public ChoiceButton(int x, int y, int w, int h, Component label, boolean selected, boolean pickable, float textScale, Runnable onPick) {
        super(x, y, w, h, label);
        this.selected = selected;
        this.pickable = pickable;
        this.onPick = onPick;
        this.textScale = textScale;
        Font font = Minecraft.getInstance().font;
        int labelSpaceWithCheck = w - LEFT_PADDING - RIGHT_PADDING - checkWidth(textScale) - CHECK_GAP;
        this.showsCheck = selected && ScaledText.fits(font, label, labelSpaceWithCheck, textScale);
        int labelSpace = this.showsCheck ? labelSpaceWithCheck : w - LEFT_PADDING - RIGHT_PADDING;
        this.label = ScaledText.fit(font, label, labelSpace, textScale);
        if (!ScaledText.fits(font, label, labelSpace, textScale)) {
            this.setTooltip(Tooltip.create(label));
        }
    }

    private static int checkWidth(float textScale) {
        return (int) Math.ceil(CHECK_PIXELS_WIDE * textScale);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int accent = GuiTheme.ACCENT_COLOR();
        boolean unavailable = !this.selected && !this.pickable;
        int background = this.selected ? 0x334FD1A5 : (this.isHovered && !unavailable ? 0x24FFFFFF : 0x14FFFFFF);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, background);
        if (this.selected) {
            g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, accent);
        }
        Font font = Minecraft.getInstance().font;
        int lineHeight = ScaledText.lineHeight(this.textScale);
        int textY = GuiTheme.centeredTextY(this.getY(), this.height, lineHeight);
        int textColor = this.selected ? 0xFFFFFFFF : unavailable ? 0x80FFFFFF : 0xD9FFFFFF;
        ScaledText.draw(g, font, this.label, this.getX() + LEFT_PADDING, textY, textColor, this.textScale);
        if (this.showsCheck) {
            int checkX = this.getX() + this.width - RIGHT_PADDING - checkWidth(this.textScale);
            int checkHeight = (int) Math.ceil(CHECK_PIXELS_HIGH * this.textScale);
            int checkY = this.getY() + (this.height - checkHeight) / 2;
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(checkX, checkY, 0.0F);
            pose.scale(this.textScale, this.textScale, 1.0F);
            for (int[] pixel : CHECK_PIXELS) {
                g.fill(pixel[0], pixel[1], pixel[0] + 1, pixel[1] + 1, accent);
            }
            pose.popPose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (this.pickable && !this.selected) {
            this.onPick.run();
        }
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
