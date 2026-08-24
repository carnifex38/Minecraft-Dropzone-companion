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
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Companion Customization - the left-panel skin gallery (Peter's own reference image: a
 * NameMC-style scrollable grid of live 3D character-preview thumbnails). A real, self-contained
 * AbstractWidget - matches CompanionScreen's own HomeRadiusSlider as the one other
 * self-contained interactive widget already in this codebase, rather than manual mouseClicked/
 * mouseScrolled overrides bolted onto the screen itself - Screen's own inherited event-routing
 * (addRenderableWidget) handles clicks/scroll for free this way.
 *
 * Owns ONE throwaway CompanionEntity, constructed against the real client Level - confirmed cheap
 * and inert (verified against decompiled Mob's own constructor: registerGoals() is skipped
 * entirely whenever the given Level.isClientSide() is true, so no AI ever spins up) - whose skin
 * id gets reassigned immediately before each visible cell's own render call, so many different
 * candidate skins can be shown at once without ever touching the REAL companion's own synced
 * state before the player actually picks one.
 *
 * Deliberately reads the companion's CURRENT skin id fresh every render call (via a Supplier)
 * rather than needing an explicit external refresh after a pick - the highlight just reflects
 * whatever the server has synced back, live, every frame, the same way the big preview panel in
 * CompanionScreen itself does.
 */
public class SkinPickerGrid extends AbstractWidget {
    private static final int CELL_WIDTH = 50;
    private static final int CELL_HEIGHT = 62;
    private static final int PREVIEW_SIZE = 44;
    private static final int CELL_PADDING = 3;
    /** Degrees the shared preview rotation advances per render call - slow enough to read as
     *  "live," not distracting. */
    private static final float ROTATION_STEP = 0.6F;

    private final Supplier<String> currentSkinIdSupplier;
    private final Consumer<String> onPick;
    private final CompanionEntity previewEntity;

    private String filter = "";
    private double scrollOffset;
    private float rotation;
    private List<SkinLibrary.SkinEntry> visibleEntries = List.of();

    public SkinPickerGrid(int x, int y, int width, int height, Supplier<String> currentSkinIdSupplier, Consumer<String> onPick) {
        super(x, y, width, height, Component.literal("Skins"));
        this.currentSkinIdSupplier = currentSkinIdSupplier;
        this.onPick = onPick;
        // A real client Level is always present while this screen is open (in-game only) - see
        // this class's own doc comment for why constructing a CompanionEntity against it is safe
        // and cheap.
        this.previewEntity = new CompanionEntity(ModEntityTypes.COMPANION.get(), Minecraft.getInstance().level);
    }

    public void setFilter(String filter) {
        this.filter = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
    }

    private int columns() {
        return Math.max(1, this.width / CELL_WIDTH);
    }

    private List<SkinLibrary.SkinEntry> filteredEntries() {
        if (this.filter.isEmpty()) {
            return List.copyOf(SkinLibrary.entries());
        }
        List<SkinLibrary.SkinEntry> result = new ArrayList<>();
        for (SkinLibrary.SkinEntry entry : SkinLibrary.entries()) {
            if (entry.displayName().toLowerCase(Locale.ROOT).contains(this.filter)) {
                result.add(entry);
            }
        }
        return result;
    }

    private int maxScroll(int columns) {
        int rows = (this.visibleEntries.size() + columns - 1) / columns;
        int contentHeight = rows * CELL_HEIGHT;
        return Math.max(0, contentHeight - this.height);
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.visibleEntries = this.filteredEntries();
        this.rotation = (this.rotation + ROTATION_STEP) % 360.0F;

        guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x66000000);

        Font font = Minecraft.getInstance().font;
        if (this.visibleEntries.isEmpty()) {
            Component message = Component.literal(SkinLibrary.entries().isEmpty()
                    ? "No skins found - drop PNGs into dropzone/skins/classic or /slim, then Refresh"
                    : "No matches");
            guiGraphics.drawWordWrap(font, message, this.getX() + CELL_PADDING, this.getY() + CELL_PADDING, this.width - CELL_PADDING * 2, 0xAAAAAA);
            return;
        }

        int columns = this.columns();
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, this.maxScroll(columns));

        guiGraphics.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
        String currentId = this.currentSkinIdSupplier.get();
        for (int i = 0; i < this.visibleEntries.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int cellX = this.getX() + col * CELL_WIDTH;
            int cellY = this.getY() + row * CELL_HEIGHT - (int) this.scrollOffset;
            if (cellY + CELL_HEIGHT < this.getY() || cellY > this.getY() + this.height) {
                continue; // vertical culling - off-screen row
            }

            SkinLibrary.SkinEntry entry = this.visibleEntries.get(i);
            boolean isCurrent = entry.id().equals(currentId);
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
        guiGraphics.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.active || !this.visible || button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int columns = this.columns();
        for (int i = 0; i < this.visibleEntries.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int cellX = this.getX() + col * CELL_WIDTH;
            int cellY = this.getY() + row * CELL_HEIGHT - (int) this.scrollOffset;
            if (mouseX >= cellX && mouseX < cellX + CELL_WIDTH && mouseY >= cellY && mouseY < cellY + CELL_HEIGHT) {
                this.onPick.accept(this.visibleEntries.get(i).id());
                return true;
            }
        }
        // The click still landed inside the panel background (a gap between cells, or below the
        // last row) - consume it anyway so it doesn't fall through to whatever's behind this tab.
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
        narrationElementOutput.add(NarratedElementType.TITLE, Component.literal("Skin picker"));
    }
}
