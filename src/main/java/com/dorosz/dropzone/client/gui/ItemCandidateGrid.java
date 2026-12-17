package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class ItemCandidateGrid<T> extends ScrollingCellGrid<ItemCandidateGrid.Entry<T>> {
    private static final int ICON_COLUMN_WIDTH = 22;
    private static final CellGridLayout LAYOUT = new CellGridLayout(64, 34, 0x33000000, 4);

    record Entry<T>(T value, ItemStack icon, String name, String searchKey) {}

    private final CellGridLayout cellLayout;
    private final List<Entry<T>> allEntries;
    private List<Entry<T>> matching;
    private String lastFilterApplied;
    private String truncatedNameUnderMouse;

    ItemCandidateGrid(int x, int y, int w, int h, Component title, Component narration, List<T> candidates, Function<T, Item> itemOf, Consumer<T> onPick) {
        this(x, y, w, h, title, narration, candidates, itemOf, onPick, LAYOUT);
    }

    ItemCandidateGrid(
            int x, int y, int w, int h, Component title, Component narration, List<T> candidates, Function<T, Item> itemOf, Consumer<T> onPick,
            CellGridLayout cellLayout
    ) {
        super(x, y, w, h, title, narration, cellLayout, entry -> onPick.accept(entry.value()));
        this.cellLayout = cellLayout;
        List<Entry<T>> entries = new ArrayList<>(candidates.size());
        for (T candidate : candidates) {
            ItemStack icon = new ItemStack(itemOf.apply(candidate));
            String name = icon.getHoverName().getString();
            entries.add(new Entry<>(candidate, icon, name, name.toLowerCase(Locale.ROOT)));
        }
        this.allEntries = entries;
        this.matching = entries;
    }

    static ItemCandidateGrid<Item> ofItems(int x, int y, int w, int h, List<Item> items, Consumer<Item> onPick) {
        Component title = Component.translatable("dropzone.widget.item_picker");
        return new ItemCandidateGrid<>(x, y, w, h, title, title, items, Function.identity(), onPick);
    }

    @Override
    protected List<Entry<T>> entriesToShow() {
        if (!this.filter().equals(this.lastFilterApplied)) {
            this.matching = this.entriesMatchingFilter();
            this.lastFilterApplied = this.filter();
        }
        return this.matching;
    }

    private List<Entry<T>> entriesMatchingFilter() {
        if (this.filter().isEmpty()) {
            return this.allEntries;
        }
        List<Entry<T>> result = new ArrayList<>();
        for (Entry<T> entry : this.allEntries) {
            if (entry.searchKey().contains(this.filter())) {
                result.add(entry);
            }
        }
        return result;
    }

    @Override
    protected Component emptyMessage() {
        return Component.translatable("dropzone.screen.picker.no_matches");
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.truncatedNameUnderMouse = null;
        super.renderWidget(g, mouseX, mouseY, partialTick);
        if (this.truncatedNameUnderMouse != null) {
            g.renderTooltip(Minecraft.getInstance().font, Component.literal(this.truncatedNameUnderMouse), mouseX, mouseY);
        }
    }

    @Override
    protected void renderCell(GuiGraphics g, Entry<T> entry, int cellX, int cellY, boolean hovered) {
        int cellWidth = this.cellLayout.cellWidth();
        int cellHeight = this.cellLayout.cellHeight();
        if (hovered) {
            g.fill(cellX, cellY, cellX + cellWidth, cellY + cellHeight, 0x33FFFFFF);
        }
        g.renderItem(entry.icon(), cellX + 4, cellY + (cellHeight - 16) / 2);
        Font font = Minecraft.getInstance().font;
        int maxWidth = cellWidth - ICON_COLUMN_WIDTH;
        boolean truncated = font.width(entry.name()) > maxWidth;
        String label = truncated ? font.plainSubstrByWidth(entry.name(), maxWidth - font.width("...")) + "..." : entry.name();
        if (hovered && truncated) {
            this.truncatedNameUnderMouse = entry.name();
        }
        g.drawString(font, Component.literal(label), cellX + ICON_COLUMN_WIDTH, cellTextTop(cellY, cellHeight, font), 0xFFFFFFFF, false);
    }

    private static int cellTextTop(int cellY, int cellHeight, Font font) {
        return cellY + (cellHeight - font.lineHeight) / 2;
    }
}
