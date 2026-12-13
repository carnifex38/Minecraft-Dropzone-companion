package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class BehaviorHintPanel extends AbstractWidget {
    record Content(Component title, Component text, List<Component> chips) {}

    static final int FULL_OVERVIEW_MIN_TEXT_WIDTH = 220;
    static final int PREVIEW_GAP = 8;
    static final int PADDING = CanvasLayout.HINT_PANEL_PADDING;

    private static final int CHIP_SIDE_PADDING = 4;
    private static final int FILL_COLOR = 0x24FFFFFF;
    private static final int BORDER_COLOR = 0x55FFFFFF;
    private static final int CHIP_FILL_COLOR = 0x33FFFFFF;

    private final boolean compact;
    private final float textScale;
    private final int textInset;
    private final int lineHeight;
    private final int bodyLineCount;
    private Content shown;
    private boolean hint;
    private FormattedCharSequence titleLine = FormattedCharSequence.EMPTY;
    private List<FormattedCharSequence> bodyLines = List.of();
    private List<FormattedCharSequence> chipLabels = List.of();
    private int[] chipWidths = new int[0];

    public BehaviorHintPanel(int x, int y, int w, boolean compact, int previewSize, float textScale, Content initial) {
        super(x, y, w, heightFor(compact, textScale), initial.title());
        this.compact = compact;
        this.textScale = textScale;
        this.textInset = insetFor(previewSize);
        this.lineHeight = ScaledText.lineHeight(textScale);
        this.bodyLineCount = CanvasLayout.hintBodyLines(compact, textScale);
        this.show(initial, false);
    }

    static int heightFor(boolean compact, float textScale) {
        return CanvasLayout.hintPanelHeight(compact, ScaledText.lineHeight(textScale), CanvasLayout.hintBodyLines(compact, textScale));
    }

    static int insetFor(int previewSize) {
        return previewSize > 0 ? previewSize + PREVIEW_GAP : 0;
    }

    static int textWidthFor(int panelWidth, int previewSize) {
        return panelWidth - 2 * PADDING - insetFor(previewSize);
    }

    static boolean chipsFit(Font font, List<Component> chips, int textWidth, float textScale) {
        int total = Math.max(0, chips.size() - 1) * CanvasLayout.HINT_PANEL_CHIP_GAP;
        for (Component chip : chips) {
            total += ScaledText.width(font, chip, textScale) + 2 * CHIP_SIDE_PADDING;
        }
        return total <= textWidth;
    }

    private int chipHeight() {
        return this.lineHeight + 2 * CanvasLayout.HINT_PANEL_CHIP_VERTICAL_PADDING;
    }

    void show(Content content, boolean asHint) {
        this.hint = asHint;
        if (content == this.shown) {
            return;
        }
        this.shown = content;
        Font font = Minecraft.getInstance().font;
        int textWidth = this.width - 2 * PADDING - this.textInset;
        this.titleLine = ScaledText.fit(font, content.title(), textWidth, this.textScale);
        this.bodyLines = ScaledText.wrap(font, content.text(), textWidth, this.textScale, this.bodyLineCount);
        if (this.compact) {
            this.chipLabels = List.of();
            this.chipWidths = new int[0];
            return;
        }
        this.layoutChips(font, content.chips(), textWidth);
    }

    private void layoutChips(Font font, List<Component> chips, int textWidth) {
        int count = chips.size();
        int[] natural = new int[count];
        for (int i = 0; i < count; i++) {
            natural[i] = ScaledText.width(font, chips.get(i), this.textScale) + 2 * CHIP_SIDE_PADDING;
        }
        this.chipWidths = CanvasLayout.shareWidths(natural, textWidth - Math.max(0, count - 1) * CanvasLayout.HINT_PANEL_CHIP_GAP);
        List<FormattedCharSequence> labels = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            labels.add(ScaledText.fit(font, chips.get(i), Math.max(0, this.chipWidths[i] - 2 * CHIP_SIDE_PADDING), this.textScale));
        }
        this.chipLabels = labels;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = this.getX();
        int top = this.getY();
        g.fill(left, top, left + this.width, top + this.height, FILL_COLOR);
        GuiTheme.drawPanelBorder(g, left, top, left + this.width, top + this.height, this.hint ? GuiTheme.ACCENT_COLOR() : BORDER_COLOR);
        Font font = Minecraft.getInstance().font;
        int textX = left + PADDING + this.textInset;
        int y = top + PADDING;
        ScaledText.draw(g, font, this.titleLine, textX, y, GuiTheme.ACCENT_COLOR(), this.textScale);
        y += this.lineHeight + CanvasLayout.HINT_PANEL_TITLE_GAP;
        for (FormattedCharSequence line : this.bodyLines) {
            ScaledText.draw(g, font, line, textX, y, 0xFFE6E6E6, this.textScale);
            y += this.lineHeight;
        }
        if (this.compact) {
            return;
        }
        int chipY = top + this.height - PADDING - this.chipHeight();
        int chipX = textX;
        for (int i = 0; i < this.chipLabels.size(); i++) {
            g.fill(chipX, chipY, chipX + this.chipWidths[i], chipY + this.chipHeight(), CHIP_FILL_COLOR);
            ScaledText.draw(
                    g, font, this.chipLabels.get(i), chipX + CHIP_SIDE_PADDING,
                    chipY + CanvasLayout.HINT_PANEL_CHIP_VERTICAL_PADDING, 0xFFD0D0D0, this.textScale
            );
            chipX += this.chipWidths[i] + CanvasLayout.HINT_PANEL_CHIP_GAP;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.shown.title());
        narrationElementOutput.add(NarratedElementType.HINT, this.shown.text());
    }
}
