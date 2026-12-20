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
import net.minecraft.world.item.ItemStack;

final class GrowthPerkCard extends AbstractWidget {
    static final int PADDING = 6;
    static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 6;
    private static final int NOTE_COLOR = 0xFFE2A04C;
    private static final int SUITS_COLOR = 0xFF8FC9B3;
    private static final int RIDDLE_COLOR = 0xFFC9B3F0;

    enum Look {
        NORMAL,
        CHOSEN,
        DIM
    }

    private final ItemStack icon;
    private final Component name;
    private final Component tag;
    private final List<FormattedCharSequence> descriptionLines;
    private final FormattedCharSequence suits;
    private final List<FormattedCharSequence> riddleLines;
    private final List<FormattedCharSequence> noteLines;
    private final Look look;
    private final int buttonRoom;

    GrowthPerkCard(int x, int y, int w, ItemStack icon, Component name, Component tag, Component description, Component riddle, Component suits, Component note, Look look, boolean buttonRoom) {
        super(x, y, w, heightFor(w, description, riddle, note, buttonRoom), name);
        Font font = Minecraft.getInstance().font;
        int textWidth = textWidth(w);
        this.icon = icon;
        this.name = name;
        this.tag = tag;
        this.descriptionLines = font.split(description, textWidth);
        this.suits = GuiText.fit(font, suits, textWidth);
        this.riddleLines = riddle.getString().isEmpty() ? List.of() : font.split(riddle, textWidth);
        this.noteLines = note.getString().isEmpty() ? List.of() : font.split(note, textWidth);
        this.look = look;
        this.buttonRoom = buttonRoom ? GrowthTabPanel.BUTTON_HEIGHT + PADDING : 0;
    }

    static int textWidth(int cardWidth) {
        return cardWidth - 2 * PADDING - ICON_SIZE - ICON_GAP;
    }

    static int heightFor(int w, Component description, Component riddle, Component note, boolean buttonRoom) {
        Font font = Minecraft.getInstance().font;
        int lines = 1 + Math.max(1, font.split(description, textWidth(w)).size()) + 1;
        if (!riddle.getString().isEmpty()) {
            lines += font.split(riddle, textWidth(w)).size();
        }
        if (!note.getString().isEmpty()) {
            lines += font.split(note, textWidth(w)).size();
        }
        int height = 2 * PADDING + lines * font.lineHeight + 2;
        return buttonRoom ? height + GrowthTabPanel.BUTTON_HEIGHT + PADDING : height;
    }

    int buttonTop() {
        return this.getY() + this.height - this.buttonRoom;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int fill = this.look == Look.DIM ? 0x0AFFFFFF : 0x14FFFFFF;
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, fill);
        if (this.look == Look.CHOSEN) {
            g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, GuiTheme.ACCENT_COLOR());
        }

        Font font = Minecraft.getInstance().font;
        boolean dim = this.look == Look.DIM;
        int bodyColor = dim ? 0x66FFFFFF : 0xB3FFFFFF;
        int nameColor = dim ? 0x99FFFFFF : 0xFFFFFFFF;
        g.renderItem(this.icon, this.getX() + PADDING, this.getY() + PADDING);

        int textX = this.getX() + PADDING + ICON_SIZE + ICON_GAP;
        int lineY = this.getY() + PADDING;
        g.drawString(font, this.name, textX, lineY, nameColor, true);
        if (!this.tag.getString().isEmpty()) {
            int tagColor = this.look == Look.CHOSEN ? GuiTheme.ACCENT_COLOR() : 0x80FFFFFF;
            g.drawString(font, this.tag, this.getX() + this.width - PADDING - font.width(this.tag), lineY, tagColor, true);
        }
        lineY += font.lineHeight + 2;
        for (FormattedCharSequence line : this.descriptionLines) {
            g.drawString(font, line, textX, lineY, bodyColor, true);
            lineY += font.lineHeight;
        }
        for (FormattedCharSequence line : this.riddleLines) {
            g.drawString(font, line, textX, lineY, dim ? 0x66C9B3F0 : RIDDLE_COLOR, true);
            lineY += font.lineHeight;
        }
        g.drawString(font, this.suits, textX, lineY, dim ? 0x668FC9B3 : SUITS_COLOR, true);
        lineY += font.lineHeight;
        for (FormattedCharSequence line : this.noteLines) {
            g.drawString(font, line, textX, lineY, NOTE_COLOR, true);
            lineY += font.lineHeight;
        }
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
