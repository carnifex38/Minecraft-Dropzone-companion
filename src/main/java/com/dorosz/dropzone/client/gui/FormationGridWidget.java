package com.dorosz.dropzone.client.gui;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import com.dorosz.dropzone.ai.formation.FormationSlot;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class FormationGridWidget extends AbstractWidget {
    private static final int CELL_SIZE = 22;
    private static final int CELL_GAP = 2;
    private static final int CELLS = FormationSlot.GRID_RADIUS * 2 + 1;
    private static final int FACE_INSET = 3;
    private static final int EMPTY_FILL = 0x22FFFFFF;
    private static final int HOVER_FILL = 0x44FFFFFF;
    private static final int CENTRE_FILL = 0x33FFFFFF;
    private static final int OCCUPIED_FILL = 0x18000000;
    private static final int FOLLOWING_BORDER = 0x80FFFFFF;
    private static final int IDLE_BORDER = 0x40FFFFFF;
    public static final int SIZE = CELLS * CELL_SIZE + (CELLS - 1) * CELL_GAP;

    private final Supplier<List<CompanionListPayload.Entry>> entries;
    private final Supplier<UUID> selectedId;
    private final BiConsumer<Integer, Integer> onPick;

    public FormationGridWidget(int x, int y, Supplier<List<CompanionListPayload.Entry>> entries, Supplier<UUID> selectedId,
                               BiConsumer<Integer, Integer> onPick) {
        super(x, y, SIZE, SIZE, Component.translatable("dropzone.widget.formation_grid"));
        this.entries = entries;
        this.selectedId = selectedId;
        this.onPick = onPick;
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        List<CompanionListPayload.Entry> current = this.entries.get();
        UUID selected = this.selectedId.get();
        for (int screenRow = 0; screenRow < CELLS; screenRow++) {
            for (int screenCol = 0; screenCol < CELLS; screenCol++) {
                int col = screenCol - FormationSlot.GRID_RADIUS;
                int row = screenRow - FormationSlot.GRID_RADIUS;
                int cellX = this.getX() + screenCol * (CELL_SIZE + CELL_GAP);
                int cellY = this.getY() + screenRow * (CELL_SIZE + CELL_GAP);
                int faceSize = CELL_SIZE - FACE_INSET * 2;
                if (col == 0 && row == 0) {
                    guiGraphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, CENTRE_FILL);
                    if (minecraft.player != null) {
                        PlayerFaceRenderer.draw(guiGraphics, minecraft.player.getSkin().texture(), cellX + FACE_INSET, cellY + FACE_INSET, faceSize);
                    }
                    continue;
                }
                CompanionListPayload.Entry occupant = occupantOf(current, selected, col, row);
                boolean hovered = this.isHovered && mouseX >= cellX && mouseX < cellX + CELL_SIZE && mouseY >= cellY && mouseY < cellY + CELL_SIZE;
                guiGraphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, hovered ? HOVER_FILL : EMPTY_FILL);
                if (occupant == null) {
                    continue;
                }
                guiGraphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, OCCUPIED_FILL);
                PlayerFaceRenderer.draw(guiGraphics, SkinLibrary.textureFor(occupant.skinId(), occupant.skinUrl()), cellX + FACE_INSET, cellY + FACE_INSET, faceSize);
                boolean isSelected = occupant.companionId().equals(selected);
                int border = isSelected ? GuiTheme.ACCENT_COLOR() : occupant.following() ? FOLLOWING_BORDER : IDLE_BORDER;
                GuiTheme.drawPanelBorder(guiGraphics, cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, border);
            }
        }
    }

    private static CompanionListPayload.Entry occupantOf(List<CompanionListPayload.Entry> current, UUID selected, int col, int row) {
        CompanionListPayload.Entry fallback = null;
        for (CompanionListPayload.Entry entry : current) {
            if (entry.slotCol() != col || entry.slotRow() != row || entry.slot().isEmpty()) {
                continue;
            }
            if (entry.companionId().equals(selected)) {
                return entry;
            }
            if (entry.following() || fallback == null) {
                fallback = entry;
            }
        }
        return fallback;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.active || !this.visible || button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int screenCol = (int) ((mouseX - this.getX()) / (CELL_SIZE + CELL_GAP));
        int screenRow = (int) ((mouseY - this.getY()) / (CELL_SIZE + CELL_GAP));
        if (screenCol < 0 || screenCol >= CELLS || screenRow < 0 || screenRow >= CELLS) {
            return false;
        }
        int col = screenCol - FormationSlot.GRID_RADIUS;
        int row = screenRow - FormationSlot.GRID_RADIUS;
        if (!FormationSlot.isAssignable(col, row)) {
            return true;
        }
        this.onPick.accept(col, row);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
