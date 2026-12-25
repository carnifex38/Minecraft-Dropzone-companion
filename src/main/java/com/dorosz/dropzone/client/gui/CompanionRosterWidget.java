package com.dorosz.dropzone.client.gui;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

final class CompanionRosterWidget extends AbstractWidget {
    static final class Scroll {
        private double offset;
        private UUID revealed;
    }

    private static final ResourceLocation HEART_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final int CARD_HEIGHT = CompanionListLayout.CARD_HEIGHT;
    private static final int CARD_GAP = 4;
    private static final int PADDING = 6;
    private static final int HEAD_SIZE = 28;
    private static final int HEAD_INSET = 5;
    private static final int TEXT_GAP = 6;
    private static final int PILL_TEXT_PADDING = 3;
    private static final int PILL_VERTICAL_PADDING = 4;
    private static final int CAP_HEIGHT = 7;
    private static final int HEART_PIXELS = 9;
    private static final int HEART_TEXT_GAP = 2;
    private static final int MAX_ROW_GAP = 3;
    private static final int HINT_PADDING = 6;
    private static final int HINT_LINE_GAP = 3;
    private static final int TILE_SIZE = 34;
    private static final int TILE_GAP = 4;
    private static final int TILE_HEAD_INSET = 3;
    private static final int HINT_HEIGHT = 40;
    private static final int HINT_MAX_LINES = 2;
    private static final int SCROLLBAR_WIDTH = 2;
    private static final int SCROLLBAR_GAP = 2;
    private static final int SCROLL_STEP = 18;
    private static final int MIN_HANDLE = 8;
    private static final int IDLE_FILL = 0x14FFFFFF;
    private static final int HOVER_FILL = 0x24FFFFFF;
    private static final int SELECTED_FILL = 0x334FD1A5;
    private static final int TRACK_COLOR = 0x33FFFFFF;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int MUTED_COLOR = 0xFFAAAAAA;
    private static final int HINT_COLOR = 0xFF707070;

    private final boolean strip;
    private final Supplier<List<CompanionListPayload.Entry>> entries;
    private final Supplier<UUID> selectedId;
    private final Consumer<UUID> onSelect;
    private final Scroll scroll;

    CompanionRosterWidget(int x, int y, int width, int height, boolean strip, Supplier<List<CompanionListPayload.Entry>> entries,
                          Supplier<UUID> selectedId, Consumer<UUID> onSelect, Scroll scroll) {
        super(x, y, width, height, Component.translatable("dropzone.widget.companion_roster"));
        this.strip = strip;
        this.entries = entries;
        this.selectedId = selectedId;
        this.onSelect = onSelect;
        this.scroll = scroll;
    }

    static void drawCard(GuiGraphics g, Font font, CompanionListPayload.Entry entry, int left, int top, int width, boolean selected, boolean hovered) {
        int right = left + width;
        g.fill(left, top, right, top + CARD_HEIGHT, selected ? SELECTED_FILL : hovered ? HOVER_FILL : IDLE_FILL);
        GuiTheme.drawPanelBorder(g, left, top, right, top + CARD_HEIGHT, selected ? GuiTheme.ACCENT_COLOR() : GuiTheme.CARD_BORDER);
        PlayerFaceRenderer.draw(g, SkinLibrary.textureFor(entry.skinId(), entry.skinUrl()), left + HEAD_INSET, top + HEAD_INSET, HEAD_SIZE);
        if (entry.hasAPickWaiting()) {
            PickWaitingBadge.drawOnFaceCorner(g, left + HEAD_INSET + HEAD_SIZE, top + HEAD_INSET);
        }

        float scale = ScaledText.currentScale();
        int lineHeight = ScaledText.lineHeight(scale);
        int heartSize = (int) Math.ceil(HEART_PIXELS * scale);
        int rowHeight = Math.max(lineHeight, heartSize);
        int rowGap = Math.max(1, Math.min(MAX_ROW_GAP, (HEAD_SIZE - 3 * rowHeight) / 2));
        int blockHeight = 3 * rowHeight + 2 * rowGap;
        int nameY = top + HEAD_INSET + Math.max(0, (HEAD_SIZE - blockHeight) / 2);
        int healthY = nameY + rowHeight + rowGap;
        int locationY = healthY + rowHeight + rowGap;

        int textLeft = left + HEAD_INSET + HEAD_SIZE + TEXT_GAP;
        int textRight = right - HEAD_INSET;
        long gameTime = clientGameTime();
        Component modeLabel = CompanionListText.modeLabel(entry);
        int pillHeight = (int) Math.ceil(CAP_HEIGHT * scale) + PILL_VERTICAL_PADDING;
        int pillLeft = textRight - ScaledText.width(font, modeLabel, scale) - 2 * PILL_TEXT_PADDING;
        int pillTop = nameY + (rowHeight - pillHeight) / 2;
        int modeColor = CompanionModeColor.of(entry);
        GuiTheme.drawPanelBorder(g, pillLeft, pillTop, textRight, pillTop + pillHeight, modeColor);
        ScaledText.draw(g, font, modeLabel.getVisualOrderText(), pillLeft + PILL_TEXT_PADDING, pillTop + PILL_VERTICAL_PADDING / 2, modeColor, scale);

        FormattedCharSequence name = ScaledText.fit(font, Component.literal(entry.name()), Math.max(0, pillLeft - TEXT_GAP - textLeft), scale);
        ScaledText.draw(g, font, name, textLeft, nameY + (rowHeight - lineHeight) / 2, TEXT_COLOR, scale);
        if (entry.healthKnown()) {
            g.blitSprite(HEART_SPRITE, textLeft, healthY + (rowHeight - heartSize) / 2, heartSize, heartSize);
            ScaledText.draw(g, font, Component.literal(CompanionListText.health(entry)).getVisualOrderText(), textLeft + heartSize + HEART_TEXT_GAP,
                    healthY + (rowHeight - lineHeight) / 2, TEXT_COLOR, scale);
        }
        FormattedCharSequence location = ScaledText.fit(font, CompanionListText.whereabouts(entry, gameTime), Math.max(0, textRight - textLeft), scale);
        ScaledText.draw(g, font, location, textLeft, locationY + (rowHeight - lineHeight) / 2,
                CompanionModeColor.whereabouts(entry, gameTime, MUTED_COLOR), scale);
    }

    static long clientGameTime() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0L : level.getGameTime();
    }

    private int itemSize() {
        return this.strip ? TILE_SIZE + TILE_GAP : CARD_HEIGHT + CARD_GAP;
    }

    private int viewportStart() {
        return (this.strip ? this.getX() : this.getY()) + PADDING;
    }

    private int viewportLength() {
        return (this.strip ? this.getWidth() : this.getHeight()) - 2 * PADDING;
    }

    private int contentLength(int count) {
        return this.strip ? Math.max(0, count * (TILE_SIZE + TILE_GAP) - TILE_GAP) : count * (CARD_HEIGHT + CARD_GAP) + HINT_HEIGHT;
    }

    private double maxScroll(int count) {
        return Math.max(0, this.contentLength(count) - this.viewportLength());
    }

    private boolean scrollable(int count) {
        return this.maxScroll(count) > 0;
    }

    private int cardWidth(int count) {
        return this.getWidth() - 2 * PADDING - (!this.strip && this.scrollable(count) ? SCROLLBAR_WIDTH + SCROLLBAR_GAP : 0);
    }

    private int indexAt(double mouseX, double mouseY, int count) {
        double along = (this.strip ? mouseX : mouseY) - this.viewportStart() + this.scroll.offset;
        double across = this.strip ? mouseY - (this.getY() + (this.getHeight() - TILE_SIZE) / 2.0) : mouseX - (this.getX() + PADDING);
        int item = this.itemSize();
        if (along < 0 || across < 0 || (this.strip && across >= TILE_SIZE) || (!this.strip && across >= this.cardWidth(count))) {
            return -1;
        }
        int index = (int) (along / item);
        double within = along - (double) index * item;
        return index < count && within < (this.strip ? TILE_SIZE : CARD_HEIGHT) ? index : -1;
    }

    private void reveal(int index, int count) {
        double start = (double) index * this.itemSize();
        double end = start + (this.strip ? TILE_SIZE : CARD_HEIGHT);
        if (start < this.scroll.offset) {
            this.scroll.offset = start;
        } else if (end > this.scroll.offset + this.viewportLength()) {
            this.scroll.offset = end - this.viewportLength();
        }
        this.scroll.offset = Mth.clamp(this.scroll.offset, 0, this.maxScroll(count));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        GuiTheme.drawPanel(g, this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight());
        List<CompanionListPayload.Entry> current = this.entries.get();
        UUID selected = this.selectedId.get();
        int count = current.size();
        int selectedIndex = -1;
        for (int i = 0; i < count; i++) {
            if (current.get(i).companionId().equals(selected)) {
                selectedIndex = i;
            }
        }
        if (selectedIndex >= 0 && !selected.equals(this.scroll.revealed)) {
            this.reveal(selectedIndex, count);
            this.scroll.revealed = selected;
        }
        this.scroll.offset = Mth.clamp(this.scroll.offset, 0, this.maxScroll(count));

        Font font = Minecraft.getInstance().font;
        int hovered = this.isMouseOver(mouseX, mouseY) ? this.indexAt(mouseX, mouseY, count) : -1;
        if (this.strip) {
            this.renderStrip(g, font, current, selected, hovered, mouseX, mouseY);
        } else {
            this.renderCards(g, font, current, selected, hovered);
        }
    }

    private void renderCards(GuiGraphics g, Font font, List<CompanionListPayload.Entry> current, UUID selected, int hovered) {
        int count = current.size();
        int left = this.getX() + PADDING;
        int top = this.getY() + PADDING;
        int width = this.cardWidth(count);
        int viewport = this.viewportLength();
        g.enableScissor(left, top, left + width, top + viewport);
        int offset = (int) Math.round(this.scroll.offset);
        for (int i = 0; i < count; i++) {
            int cardTop = top + i * (CARD_HEIGHT + CARD_GAP) - offset;
            if (cardTop + CARD_HEIGHT < top || cardTop > top + viewport) {
                continue;
            }
            CompanionListPayload.Entry entry = current.get(i);
            drawCard(g, font, entry, left, cardTop, width, entry.companionId().equals(selected), i == hovered);
        }
        int hintTop = top + count * (CARD_HEIGHT + CARD_GAP) - offset;
        if (hintTop < top + viewport && hintTop + HINT_HEIGHT > top) {
            this.renderHint(g, font, left, hintTop, width);
        }
        g.disableScissor();
        if (this.scrollable(count)) {
            int trackX = this.getX() + this.getWidth() - PADDING + SCROLLBAR_GAP;
            g.fill(trackX, top, trackX + SCROLLBAR_WIDTH, top + viewport, TRACK_COLOR);
            double max = this.maxScroll(count);
            int handle = Math.max(MIN_HANDLE, (int) (viewport * (viewport / (double) this.contentLength(count))));
            int handleY = top + (int) ((viewport - handle) * (this.scroll.offset / max));
            g.fill(trackX, handleY, trackX + SCROLLBAR_WIDTH, handleY + handle, GuiTheme.ACCENT_COLOR());
        }
    }

    private void renderHint(GuiGraphics g, Font font, int left, int top, int width) {
        ItemSlotCell.drawDashedBorder(g, left, top, width, HINT_HEIGHT, GuiTheme.CARD_BORDER);
        float scale = ScaledText.currentScale();
        int lineHeight = ScaledText.lineHeight(scale);
        int textWidth = width - 2 * HINT_PADDING;
        int centerX = left + width / 2;
        FormattedCharSequence title = ScaledText.fit(font, Component.translatable("dropzone.screen.companion_list.tame_title"), textWidth, scale);
        List<FormattedCharSequence> lines = ScaledText.wrap(font, Component.translatable("dropzone.screen.companion_list.tame_hint"), textWidth, scale, HINT_MAX_LINES);
        int blockHeight = lineHeight + HINT_LINE_GAP + lines.size() * lineHeight;
        int y = top + Math.max(0, (HINT_HEIGHT - blockHeight) / 2);
        ScaledText.draw(g, font, title, centerX - ScaledText.width(font, title, scale) / 2, y, MUTED_COLOR, scale);
        y += lineHeight + HINT_LINE_GAP;
        for (FormattedCharSequence line : lines) {
            ScaledText.draw(g, font, line, centerX - ScaledText.width(font, line, scale) / 2, y, HINT_COLOR, scale);
            y += lineHeight;
        }
    }

    private void renderStrip(GuiGraphics g, Font font, List<CompanionListPayload.Entry> current, UUID selected, int hovered, int mouseX, int mouseY) {
        int count = current.size();
        int left = this.getX() + PADDING;
        int top = this.getY() + (this.getHeight() - TILE_SIZE) / 2;
        int viewport = this.viewportLength();
        g.enableScissor(left, this.getY(), left + viewport, this.getY() + this.getHeight());
        int offset = (int) Math.round(this.scroll.offset);
        for (int i = 0; i < count; i++) {
            int tileLeft = left + i * (TILE_SIZE + TILE_GAP) - offset;
            if (tileLeft + TILE_SIZE < left || tileLeft > left + viewport) {
                continue;
            }
            CompanionListPayload.Entry entry = current.get(i);
            boolean isSelected = entry.companionId().equals(selected);
            g.fill(tileLeft, top, tileLeft + TILE_SIZE, top + TILE_SIZE, isSelected ? SELECTED_FILL : i == hovered ? HOVER_FILL : IDLE_FILL);
            GuiTheme.drawPanelBorder(g, tileLeft, top, tileLeft + TILE_SIZE, top + TILE_SIZE, isSelected ? GuiTheme.ACCENT_COLOR() : GuiTheme.CARD_BORDER);
            PlayerFaceRenderer.draw(g, SkinLibrary.textureFor(entry.skinId(), entry.skinUrl()), tileLeft + TILE_HEAD_INSET, top + TILE_HEAD_INSET, TILE_SIZE - 2 * TILE_HEAD_INSET);
            if (entry.hasAPickWaiting()) {
                PickWaitingBadge.drawOnFaceCorner(g, tileLeft + TILE_SIZE - TILE_HEAD_INSET, top + TILE_HEAD_INSET);
            }
        }
        g.disableScissor();
        if (hovered >= 0) {
            g.renderTooltip(font, Component.literal(current.get(hovered).name()), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        List<CompanionListPayload.Entry> current = this.entries.get();
        int index = this.indexAt(mouseX, mouseY, current.size());
        if (index >= 0) {
            this.onSelect.accept(current.get(index).companionId());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int count = this.entries.get().size();
        if (!this.isMouseOver(mouseX, mouseY) || !this.scrollable(count)) {
            return false;
        }
        double amount = scrollY != 0 ? scrollY : scrollX;
        this.scroll.offset = Mth.clamp(this.scroll.offset - amount * SCROLL_STEP, 0, this.maxScroll(count));
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
