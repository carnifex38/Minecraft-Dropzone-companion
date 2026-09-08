package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class ItemCandidateGrid extends AbstractWidget {
    private static final int CELL_WIDTH = 64;
    private static final int CELL_HEIGHT = 34;

    private record Entry(Item item, ItemStack icon, String name, String searchKey) {}

    private final List<Entry> allEntries;
    private final Consumer<Item> onPick;
    private List<Entry> visible;
    private String filter = "";
    private String lastFilterApplied;
    private double scrollOffset;

    ItemCandidateGrid(int x, int y, int w, int h, List<Item> items, Consumer<Item> onPick) {
        super(x, y, w, h, Component.translatable("dropzone.widget.item_picker"));
        List<Entry> entries = new ArrayList<>(items.size());
        for (Item item : items) {
            ItemStack icon = new ItemStack(item);
            String name = icon.getHoverName().getString();
            entries.add(new Entry(item, icon, name, name.toLowerCase(Locale.ROOT)));
        }
        this.allEntries = entries;
        this.visible = entries;
        this.onPick = onPick;
    }

    void setFilter(String filter) {
        this.filter = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
    }

    private int columns() {
        return Math.max(1, this.width / CELL_WIDTH);
    }

    private List<Entry> filtered() {
        if (this.filter.isEmpty()) {
            return this.allEntries;
        }
        List<Entry> result = new ArrayList<>();
        for (Entry entry : this.allEntries) {
            if (entry.searchKey().contains(this.filter)) {
                result.add(entry);
            }
        }
        return result;
    }

    private int maxScroll(int columns) {
        int rows = (this.visible.size() + columns - 1) / columns;
        int contentHeight = rows * CELL_HEIGHT;
        return Math.max(0, contentHeight - this.height);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!this.filter.equals(this.lastFilterApplied)) {
            this.visible = this.filtered();
            this.lastFilterApplied = this.filter;
        }

        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x33000000);

        Font font = Minecraft.getInstance().font;
        if (this.visible.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("dropzone.screen.picker.no_matches"), this.getX() + 4, this.getY() + 4, this.width - 8, 0xAAAAAA);
            return;
        }

        int columns = this.columns();
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, this.maxScroll(columns));

        g.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
        for (int i = 0; i < this.visible.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int cellX = this.getX() + col * CELL_WIDTH;
            int cellY = this.getY() + row * CELL_HEIGHT - (int) this.scrollOffset;
            if (cellY + CELL_HEIGHT < this.getY() || cellY > this.getY() + this.height) {
                continue;
            }
            Entry entry = this.visible.get(i);
            boolean hovered = mouseX >= cellX && mouseX < cellX + CELL_WIDTH && mouseY >= cellY && mouseY < cellY + CELL_HEIGHT;
            if (hovered) {
                g.fill(cellX, cellY, cellX + CELL_WIDTH, cellY + CELL_HEIGHT, 0x33FFFFFF);
            }
            g.renderItem(entry.icon(), cellX + 4, cellY + 4);
            int maxWidth = CELL_WIDTH - 22;
            String label = font.width(entry.name()) <= maxWidth ? entry.name() : font.plainSubstrByWidth(entry.name(), maxWidth - font.width("...")) + "...";
            g.drawString(font, Component.literal(label), cellX + 22, cellY + 8, 0xFFFFFFFF, false);
        }
        g.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int columns = this.columns();
        for (int i = 0; i < this.visible.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int cellX = this.getX() + col * CELL_WIDTH;
            int cellY = this.getY() + row * CELL_HEIGHT - (int) this.scrollOffset;
            if (mouseX >= cellX && mouseX < cellX + CELL_WIDTH && mouseY >= cellY && mouseY < cellY + CELL_HEIGHT) {
                this.onPick.accept(this.visible.get(i).item());
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * (CELL_HEIGHT / 2.0), 0, this.maxScroll(this.columns()));
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, Component.translatable("dropzone.widget.item_picker"));
    }
}
