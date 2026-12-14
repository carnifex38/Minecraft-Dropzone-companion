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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

final class TagCandidateList extends AbstractWidget {
    private static final int ROW_HEIGHT = 20;

    record Candidate(ResourceLocation id, ItemStack icon) {}

    private record Row(ResourceLocation id, ItemStack icon, String label) {}

    private final List<Row> allRows;
    private final Consumer<ResourceLocation> onPick;
    private List<Row> visible;
    private String filter = "";
    private String lastFilterApplied;
    private double scrollOffset;

    TagCandidateList(int x, int y, int w, int h, List<Candidate> candidates, Consumer<ResourceLocation> onPick) {
        super(x, y, w, h, Component.translatable("dropzone.widget.tag_picker"));
        List<Row> rows = new ArrayList<>(candidates.size());
        for (Candidate candidate : candidates) {
            rows.add(new Row(candidate.id(), candidate.icon(), "#" + candidate.id()));
        }
        this.allRows = rows;
        this.visible = rows;
        this.onPick = onPick;
    }

    void setFilter(String filter) {
        this.filter = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
    }

    private List<Row> filtered() {
        if (this.filter.isEmpty()) {
            return this.allRows;
        }
        List<Row> result = new ArrayList<>();
        for (Row row : this.allRows) {
            if (row.label().toLowerCase(Locale.ROOT).contains(this.filter)) {
                result.add(row);
            }
        }
        return result;
    }

    private int maxScroll() {
        return Math.max(0, this.visible.size() * ROW_HEIGHT - this.height);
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
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, this.maxScroll());

        g.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
        for (int i = 0; i < this.visible.size(); i++) {
            int rowY = this.getY() + i * ROW_HEIGHT - (int) this.scrollOffset;
            if (rowY + ROW_HEIGHT < this.getY() || rowY > this.getY() + this.height) {
                continue;
            }
            Row row = this.visible.get(i);
            boolean hovered = mouseX >= this.getX() && mouseX < this.getX() + this.width && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            if (hovered) {
                g.fill(this.getX(), rowY, this.getX() + this.width, rowY + ROW_HEIGHT, 0x33FFFFFF);
            }
            g.renderItem(row.icon(), this.getX() + 2, rowY + 2);
            int maxWidth = this.width - 26;
            String label = font.width(row.label()) <= maxWidth ? row.label() : font.plainSubstrByWidth(row.label(), maxWidth - font.width("...")) + "...";
            g.drawString(font, Component.literal(label), this.getX() + 22, rowY + (ROW_HEIGHT - font.lineHeight) / 2, 0xFFFFFFFF, false);
        }
        g.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int index = (int) ((mouseY - this.getY() + this.scrollOffset) / ROW_HEIGHT);
        if (index >= 0 && index < this.visible.size()) {
            this.onPick.accept(this.visible.get(index).id());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * (ROW_HEIGHT / 2.0), 0, this.maxScroll());
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, Component.translatable("dropzone.widget.tag_picker"));
    }
}
