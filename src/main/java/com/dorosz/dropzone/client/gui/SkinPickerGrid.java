package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class SkinPickerGrid extends ScrollingCellGrid<SkinLibrary.SkinEntry> {
    private static final int CELL_WIDTH = 50;
    private static final int CELL_HEIGHT = 62;
    private static final int PREVIEW_SIZE = 44;
    private static final int CELL_PADDING = 3;
    private static final CellGridLayout LAYOUT = new CellGridLayout(CELL_WIDTH, CELL_HEIGHT, 0x66000000, CELL_PADDING);

    private static final float ROTATION_STEP = 0.6F;

    private final Supplier<String> currentSkinIdSupplier;
    private final CompanionEntity previewEntity;

    private float rotation;
    private String currentSkinId;

    public SkinPickerGrid(int x, int y, int width, int height, Supplier<String> currentSkinIdSupplier, Consumer<String> onPick) {
        super(x, y, width, height, Component.translatable("dropzone.widget.skin_picker"), LAYOUT, entry -> onPick.accept(entry.id()));
        this.currentSkinIdSupplier = currentSkinIdSupplier;

        this.previewEntity = new CompanionEntity(ModEntityTypes.COMPANION.get(), Minecraft.getInstance().level);
    }

    @Override
    protected List<SkinLibrary.SkinEntry> entriesToShow() {
        if (this.filter().isEmpty()) {
            return List.copyOf(SkinLibrary.entries());
        }
        List<SkinLibrary.SkinEntry> result = new ArrayList<>();
        for (SkinLibrary.SkinEntry entry : SkinLibrary.entries()) {
            if (entry.displayName().toLowerCase(Locale.ROOT).contains(this.filter())) {
                result.add(entry);
            }
        }
        return result;
    }

    @Override
    protected Component emptyMessage() {
        return Component.translatable(SkinLibrary.entries().isEmpty()
                ? "dropzone.screen.skin_picker.no_skins_found"
                : "dropzone.screen.picker.no_matches");
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.rotation = (this.rotation + ROTATION_STEP) % 360.0F;
        this.currentSkinId = this.currentSkinIdSupplier.get();
        super.renderWidget(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderCell(GuiGraphics guiGraphics, SkinLibrary.SkinEntry entry, int cellX, int cellY, boolean hovered) {
        Font font = Minecraft.getInstance().font;
        boolean isCurrent = entry.id().equals(this.currentSkinId);
        int previewX1 = cellX + CELL_PADDING;
        int previewY1 = cellY + CELL_PADDING;
        int previewX2 = previewX1 + PREVIEW_SIZE;
        int previewY2 = previewY1 + PREVIEW_SIZE;

        guiGraphics.fill(previewX1 - 1, previewY1 - 1, previewX2 + 1, previewY2 + 1, isCurrent ? 0xFFFFD700 : 0xFF555555);
        guiGraphics.fill(previewX1, previewY1, previewX2, previewY2, 0xFF1E1E1E);

        this.previewEntity.setSkinId(entry.id());
        EntityPreviewRenderer.renderRotating(
                guiGraphics, previewX1, previewY1, previewX2, previewY2, 0.0F, this.rotation, this.previewEntity
        );

        String label = font.width(entry.displayName()) <= CELL_WIDTH - CELL_PADDING * 2
                ? entry.displayName()
                : font.plainSubstrByWidth(entry.displayName(), CELL_WIDTH - CELL_PADDING * 2 - font.width("...")) + "...";
        guiGraphics.drawCenteredString(
                font, Component.literal(label), cellX + CELL_WIDTH / 2, previewY2 + 1, isCurrent ? 0xFFFFD700 : 0xFFFFFFFF
        );
    }
}
