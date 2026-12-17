package com.dorosz.dropzone.client.gui;

import java.util.BitSet;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import com.dorosz.dropzone.worksite.FieldCropPlan;
import com.dorosz.dropzone.worksite.FieldGeometry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class FieldPlanGridWidget extends AbstractWidget {
    private static final int MAX_CELL_SIZE = 28;
    private static final int MIN_CELL_SIZE = 4;
    private static final int CELL_GAP = 1;
    private static final int STATUS_GAP = 4;
    private static final int MAX_STATUS_LINES = 3;
    private static final int ICON_SIZE = 16;
    private static final int CELL_FILL = 0x26FFFFFF;
    private static final int LEFT_EMPTY_FILL = 0x14000000;
    private static final int LEFT_EMPTY_BORDER = 0x40FFFFFF;
    private static final int MARKER_FILL = 0x663F76E4;
    private static final int HOVER_FILL = 0x33FFFFFF;
    private static final int SELECTED_FILL_ALPHA = 0x55000000;
    private static final int STATUS_COLOR = 0xB3FFFFFF;
    private static final ItemStack MARKER_ICON = new ItemStack(Items.WATER_BUCKET);

    private final int columns;
    private final int rows;
    private final FieldCropPlan plan;
    private final ResourceLocation unassignedCrop;
    private final BitSet selection;
    private final Function<ResourceLocation, ItemStack> iconOf;
    private final float textScale;
    private final int statusLines;

    private int anchorCell = -1;
    private BitSet selectionBeforeDrag = new BitSet();
    private boolean dragging;

    FieldPlanGridWidget(
            int x, int y, int width, int height, int columns, int rows, FieldCropPlan plan, ResourceLocation unassignedCrop,
            BitSet selection, Function<ResourceLocation, ItemStack> iconOf
    ) {
        super(x, y, width, height, Component.translatable("dropzone.widget.field_plan"));
        this.columns = columns;
        this.rows = rows;
        this.plan = plan;
        this.unassignedCrop = unassignedCrop;
        this.selection = selection;
        this.iconOf = iconOf;
        this.textScale = ScaledText.currentScale();
        int hintLines = ScaledText.lineCount(Minecraft.getInstance().font, Component.translatable("dropzone.worksite.plan_hint"), width, this.textScale);
        this.statusLines = Mth.clamp(hintLines, 1, MAX_STATUS_LINES);
    }

    int selectedCount() {
        return this.selection.cardinality();
    }

    void selectAll() {
        for (int row = 0; row < this.rows; row++) {
            for (int column = 0; column < this.columns; column++) {
                if (!this.isMarker(column, row)) {
                    this.selection.set(cellIndex(column, row));
                }
            }
        }
    }

    void clearSelection() {
        this.selection.clear();
    }

    void assignSelected(ResourceLocation crop) {
        this.forEachSelected((side, forward) -> this.plan.assign(side, forward, crop));
    }

    void leaveSelectedEmpty() {
        this.forEachSelected(this.plan::leaveEmpty);
    }

    private void forEachSelected(BiConsumer<Integer, Integer> action) {
        for (int index = this.selection.nextSetBit(0); index >= 0; index = this.selection.nextSetBit(index + 1)) {
            action.accept(this.sideOf(index % FieldCropPlan.SPAN), this.forwardOf(index / FieldCropPlan.SPAN));
        }
    }

    private static int cellIndex(int column, int row) {
        return row * FieldCropPlan.SPAN + column;
    }

    private int sideOf(int column) {
        return FieldGeometry.sideMin(this.columns) + column;
    }

    private int forwardOf(int row) {
        return FieldGeometry.forwardMax(this.rows) - row;
    }

    private boolean isMarker(int column, int row) {
        return this.sideOf(column) == 0 && this.forwardOf(row) == 0;
    }

    private int cellSize() {
        int fitWidth = (this.width - (this.columns - 1) * CELL_GAP) / this.columns;
        int fitHeight = (this.height - this.statusHeight() - (this.rows - 1) * CELL_GAP) / this.rows;
        return Mth.clamp(Math.min(fitWidth, fitHeight), MIN_CELL_SIZE, MAX_CELL_SIZE);
    }

    private int statusHeight() {
        return STATUS_GAP + this.statusLines * ScaledText.lineHeight(this.textScale);
    }

    private int gridLeft(int cellSize) {
        return this.getX() + (this.width - (this.columns * (cellSize + CELL_GAP) - CELL_GAP)) / 2;
    }

    private int cellAt(double mouseX, double mouseY, boolean clampToGrid) {
        int step = this.cellSize() + CELL_GAP;
        int column = (int) Math.floor((mouseX - this.gridLeft(this.cellSize())) / step);
        int row = (int) Math.floor((mouseY - this.getY()) / step);
        if (clampToGrid) {
            return cellIndex(Mth.clamp(column, 0, this.columns - 1), Mth.clamp(row, 0, this.rows - 1));
        }
        if (column < 0 || column >= this.columns || row < 0 || row >= this.rows) {
            return -1;
        }
        return cellIndex(column, row);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int size = this.cellSize();
        int left = this.gridLeft(size);
        int hoveredCell = this.isHovered ? this.cellAt(mouseX, mouseY, false) : -1;
        int selectedFill = (GuiTheme.ACCENT_COLOR() & 0x00FFFFFF) | SELECTED_FILL_ALPHA;
        for (int row = 0; row < this.rows; row++) {
            for (int column = 0; column < this.columns; column++) {
                int cellX = left + column * (size + CELL_GAP);
                int cellY = this.getY() + row * (size + CELL_GAP);
                this.renderCell(g, column, row, cellX, cellY, size);
                int index = cellIndex(column, row);
                if (index == hoveredCell) {
                    g.fill(cellX, cellY, cellX + size, cellY + size, HOVER_FILL);
                }
                if (this.selection.get(index)) {
                    g.fill(cellX, cellY, cellX + size, cellY + size, selectedFill);
                    GuiTheme.drawPanelBorder(g, cellX, cellY, cellX + size, cellY + size, GuiTheme.ACCENT_COLOR());
                }
            }
        }
        Font font = Minecraft.getInstance().font;
        Component status = this.selection.isEmpty()
                ? Component.translatable("dropzone.worksite.plan_hint")
                : Component.translatable("dropzone.worksite.plan_selected", this.selection.cardinality());
        int lineHeight = ScaledText.lineHeight(this.textScale);
        int statusTop = this.getY() + this.height - this.statusLines * lineHeight;
        List<FormattedCharSequence> lines = ScaledText.wrap(font, status, this.width, this.textScale, this.statusLines);
        for (int line = 0; line < lines.size(); line++) {
            ScaledText.draw(g, font, lines.get(line), this.getX(), statusTop + line * lineHeight, STATUS_COLOR, this.textScale);
        }
    }

    private void renderCell(GuiGraphics g, int column, int row, int cellX, int cellY, int size) {
        if (this.isMarker(column, row)) {
            g.fill(cellX, cellY, cellX + size, cellY + size, MARKER_FILL);
            this.renderIcon(g, MARKER_ICON, cellX, cellY, size);
            return;
        }
        int side = this.sideOf(column);
        int forward = this.forwardOf(row);
        ResourceLocation crop = this.plan.cropAt(side, forward, this.unassignedCrop);
        if (crop == null) {
            g.fill(cellX, cellY, cellX + size, cellY + size, LEFT_EMPTY_FILL);
            GuiTheme.drawPanelBorder(g, cellX, cellY, cellX + size, cellY + size, LEFT_EMPTY_BORDER);
            return;
        }
        g.fill(cellX, cellY, cellX + size, cellY + size, CELL_FILL);
        this.renderIcon(g, this.iconOf.apply(crop), cellX, cellY, size);
    }

    private void renderIcon(GuiGraphics g, ItemStack icon, int cellX, int cellY, int size) {
        float scale = Math.min(1.0F, (size - 2) / (float) ICON_SIZE);
        float iconX = cellX + (size - ICON_SIZE * scale) / 2.0F;
        float iconY = cellY + (size - ICON_SIZE * scale) / 2.0F;
        g.pose().pushPose();
        g.pose().translate(iconX, iconY, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.active || !this.visible || button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int cell = this.cellAt(mouseX, mouseY, false);
        if (cell < 0 || this.isMarker(cell % FieldCropPlan.SPAN, cell / FieldCropPlan.SPAN)) {
            return true;
        }
        if (Screen.hasControlDown() && this.selection.get(cell)) {
            this.selection.clear(cell);
            this.dragging = false;
            return true;
        }
        this.selectionBeforeDrag = Screen.hasShiftDown() || Screen.hasControlDown() ? (BitSet) this.selection.clone() : new BitSet();
        this.anchorCell = cell;
        this.dragging = true;
        this.selectRectangleTo(cell);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.dragging || button != 0) {
            return false;
        }
        this.selectRectangleTo(this.cellAt(mouseX, mouseY, true));
        return true;
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        this.dragging = false;
    }

    private void selectRectangleTo(int cell) {
        int firstColumn = Math.min(this.anchorCell % FieldCropPlan.SPAN, cell % FieldCropPlan.SPAN);
        int lastColumn = Math.max(this.anchorCell % FieldCropPlan.SPAN, cell % FieldCropPlan.SPAN);
        int firstRow = Math.min(this.anchorCell / FieldCropPlan.SPAN, cell / FieldCropPlan.SPAN);
        int lastRow = Math.max(this.anchorCell / FieldCropPlan.SPAN, cell / FieldCropPlan.SPAN);
        this.selection.clear();
        this.selection.or(this.selectionBeforeDrag);
        for (int row = firstRow; row <= lastRow; row++) {
            for (int column = firstColumn; column <= lastColumn; column++) {
                if (!this.isMarker(column, row)) {
                    this.selection.set(cellIndex(column, row));
                }
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
