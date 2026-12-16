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
    private static final int CELL_WIDTH = 64;
    private static final int CELL_HEIGHT = 34;
    private static final CellGridLayout LAYOUT = new CellGridLayout(CELL_WIDTH, CELL_HEIGHT, 0x33000000, 4);

    record Entry<T>(T value, ItemStack icon, String name, String searchKey) {}

    private final List<Entry<T>> allEntries;
    private List<Entry<T>> matching;
    private String lastFilterApplied;

    ItemCandidateGrid(int x, int y, int w, int h, Component title, Component narration, List<T> candidates, Function<T, Item> itemOf, Consumer<T> onPick) {
        super(x, y, w, h, title, narration, LAYOUT, entry -> onPick.accept(entry.value()));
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
    protected void renderCell(GuiGraphics g, Entry<T> entry, int cellX, int cellY, boolean hovered) {
        if (hovered) {
            g.fill(cellX, cellY, cellX + CELL_WIDTH, cellY + CELL_HEIGHT, 0x33FFFFFF);
        }
        g.renderItem(entry.icon(), cellX + 4, cellY + 4);
        Font font = Minecraft.getInstance().font;
        int maxWidth = CELL_WIDTH - 22;
        String label = font.width(entry.name()) <= maxWidth ? entry.name() : font.plainSubstrByWidth(entry.name(), maxWidth - font.width("...")) + "...";
        g.drawString(font, Component.literal(label), cellX + 22, cellY + 8, 0xFFFFFFFF, false);
    }
}
