package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.compat.AccessorySlotGroup;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.inventory.AccessorySlot;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.OpenCompanionBackpackPayload;
import com.dorosz.dropzone.network.SetArmorVisibilityPayload;
import com.dorosz.dropzone.network.SetCompanionAccessoryRenderPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionInventoryScreen extends AbstractContainerScreen<CompanionMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final ResourceLocation SCROLLER_SPRITE = ResourceLocation.withDefaultNamespace("container/villager/scroller");
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = CompanionMenu.PANEL_HEIGHT;

    private float xMouse;
    private float yMouse;

    public CompanionInventoryScreen(CompanionMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CompanionMenu.PLAYER_PANEL_X + PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
        this.inventoryLabelY = 10000;
    }

    private static final int BUTTON_ROW_X = 4;
    private static final int BUTTON_ROW_Y = 4;
    private static final int BUTTON_ROW_GAP = 4;
    private static final int BUTTON_ROW_HEIGHT = 14;
    private static final int BACK_BUTTON_WIDTH = 50;
    private static final int BACKPACK_BUTTON_WIDTH = 62;
    private static final int TITLE_CLEARANCE = 6;
    private static final int VISIBILITY_DOT_SIZE = 7;
    private static final int ACCESSORY_DOT_OFFSET_X = 11;
    private static final int ACCESSORY_DOT_OFFSET_Y = -1;
    private static final int SCROLL_TRACK_X = CompanionMenu.BACKPACK_GRID_X + CompanionMenu.BACKPACK_COLUMNS * CompanionMenu.SLOT_PITCH + 3;
    private static final int SCROLL_TRACK_WIDTH = 8;
    private static final int SCROLL_THUMB_WIDTH = 6;
    private static final int SCROLL_THUMB_HEIGHT = 27;
    private static final int SCROLL_EXTRA_WIDTH = 12;
    private static final int FULL_SCREEN_BUTTON_WIDTH = 66;
    private static final int FULL_SCREEN_BUTTON_HEIGHT = 13;
    private static final int TRACK_BORDER_COLOR = 0xFF373737;
    private static final int TRACK_FILL_COLOR = 0xFF8B8B8B;
    private static final int PANEL_HEADER_TEXT_COLOR = 0x404040;

    private Button backpackButton;
    private Button fullScreenButton;
    private final List<VisibilityDot> accessoryDots = new ArrayList<>();
    private boolean draggingScrollbar;
    private int placedBottomPanelHeight;
    private int placedAccessoryExtent;

    @Override
    protected void init() {
        super.init();
        this.applyPlacement();
        Button backButton = Button.builder(Component.translatable("dropzone.screen.inventory.back"), b -> this.goBack())
                .bounds(BUTTON_ROW_X, BUTTON_ROW_Y, BACK_BUTTON_WIDTH, BUTTON_ROW_HEIGHT)
                .build();
        this.addRenderableWidget(backButton);

        this.backpackButton = Button.builder(Component.translatable("dropzone.screen.inventory.backpack"), b -> this.toggleBackpack())
                .bounds(BUTTON_ROW_X + BACK_BUTTON_WIDTH + BUTTON_ROW_GAP, BUTTON_ROW_Y, BACKPACK_BUTTON_WIDTH, BUTTON_ROW_HEIGHT)
                .build();
        this.addRenderableWidget(this.backpackButton);

        this.fullScreenButton = Button.builder(Component.translatable("dropzone.screen.inventory.backpack_full"), b -> this.openFullBackpackScreen())
                .bounds(0, 0, FULL_SCREEN_BUTTON_WIDTH, FULL_SCREEN_BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(this.fullScreenButton);
        this.refreshIntegrationButtons();

        CompanionEntity companion = this.getMenu().getCompanion();
        for (int i = 0; i < CompanionMenu.ARMOR_ORDER.length; i++) {
            EquipmentSlot slot = CompanionMenu.ARMOR_ORDER[i];
            int slotX = this.leftPos + CompanionMenu.COMPANION_PANEL_X + CompanionMenu.ARMOR_X;
            int slotY = this.topPos + CompanionMenu.ARMOR_Y + i * 18;

            int dotX = slotX + 18 - VISIBILITY_DOT_SIZE / 2;
            int dotY = slotY - VISIBILITY_DOT_SIZE / 2;
            this.addRenderableWidget(new VisibilityDot(
                    dotX, dotY, VISIBILITY_DOT_SIZE, armorPieceName(slot),
                    "dropzone.tooltip.armor_hidden", "dropzone.tooltip.armor_shown",
                    () -> companion.isArmorHidden(slot),
                    hidden -> {
                        companion.setArmorHidden(slot, hidden);
                        PacketDistributor.sendToServer(new SetArmorVisibilityPayload(companion.getId(), slot, hidden));
                    }
            ));
        }

        this.accessoryDots.clear();
        for (AccessorySlot slot : this.getMenu().accessorySlots()) {
            AccessorySlotGroup group = slot.group();
            if (!group.renderToggleable()) {
                continue;
            }
            int index = slot.indexInGroup();
            VisibilityDot dot = new VisibilityDot(
                    this.leftPos + slot.x + ACCESSORY_DOT_OFFSET_X, this.topPos + slot.y + ACCESSORY_DOT_OFFSET_Y, VISIBILITY_DOT_SIZE, group.name(),
                    "dropzone.tooltip.accessory_hidden", "dropzone.tooltip.accessory_shown",
                    () -> !group.renderVisible().test(index),
                    hidden -> {
                        CompanionAccessories.setRenderVisible(companion, group.id(), index, !hidden);
                        PacketDistributor.sendToServer(new SetCompanionAccessoryRenderPayload(companion.getId(), group.id(), index, !hidden));
                    }
            );
            this.accessoryDots.add(dot);
            this.addWidget(dot);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.refreshIntegrationButtons();
        this.syncPlacement();
    }

    private int accessoryExtent() {
        CompanionMenu menu = this.getMenu();
        return menu.accessorySlots().isEmpty() ? 0 : -menu.accessoryPanelX();
    }

    private int shownBackpackPanelHeight() {
        return this.getMenu().backpackPanelShown() ? this.backpackPanelHeight() : 0;
    }

    private boolean backpackPanelFits() {
        return CanvasLayout.bottomPanelFits(this.height, PANEL_HEIGHT, this.backpackPanelHeight(), CompanionMenu.BACKPACK_FOOTER_HEIGHT);
    }

    private void applyPlacement() {
        this.placedAccessoryExtent = this.accessoryExtent();
        this.placedBottomPanelHeight = this.shownBackpackPanelHeight();
        this.leftPos = CanvasLayout.inventoryLeft(this.width, this.imageWidth, this.placedAccessoryExtent);
        this.topPos = CanvasLayout.inventoryTop(this.height, this.imageHeight, this.placedBottomPanelHeight);
    }

    private void syncPlacement() {
        if (this.getMenu().backpackPanelShown() && !this.backpackPanelFits()) {
            this.setBackpackPanel(false);
            return;
        }
        if (this.placedBottomPanelHeight != this.shownBackpackPanelHeight() || this.placedAccessoryExtent != this.accessoryExtent()) {
            this.rebuildWidgets();
        }
    }

    private void toggleBackpack() {
        if (this.getMenu().backpackPanelShown()) {
            this.setBackpackPanel(false);
        } else if (this.backpackPanelFits()) {
            this.setBackpackPanel(true);
        } else {
            this.openFullBackpackScreen();
        }
    }

    private void refreshIntegrationButtons() {
        CompanionMenu menu = this.getMenu();
        this.backpackButton.visible = menu.backpackAvailable();
        this.backpackButton.active = menu.backpackAvailable();
        boolean panelShown = menu.backpackPanelShown();
        this.fullScreenButton.visible = panelShown;
        this.fullScreenButton.active = panelShown;
        this.fullScreenButton.setPosition(
                this.leftPos + this.backpackPanelWidth() - CompanionMenu.BACKPACK_GRID_X - FULL_SCREEN_BUTTON_WIDTH,
                this.topPos + PANEL_HEIGHT + 2
        );
    }

    private void setBackpackPanel(boolean open) {
        CompanionMenu menu = this.getMenu();
        menu.setBackpackPanelLocal(open);
        this.minecraft.gameMode.handleInventoryButtonClick(
                menu.containerId, open ? CompanionMenu.OPEN_BACKPACK_PANEL : CompanionMenu.CLOSE_BACKPACK_PANEL);
        this.syncPlacement();
    }

    private void setScrollRow(int row) {
        CompanionMenu menu = this.getMenu();
        int clamped = Math.max(0, Math.min(row, CompanionMenu.maxScrollRow(menu.backpackSlotCount())));
        if (clamped == menu.backpackScrollRow()) {
            return;
        }
        menu.setBackpackScrollRowLocal(clamped);
        this.minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CompanionMenu.SCROLL_BACKPACK_BASE + clamped);
    }

    private void openFullBackpackScreen() {
        PacketDistributor.sendToServer(new OpenCompanionBackpackPayload(this.getMenu().getCompanion().getId()));
    }

    private void goBack() {
        CompanionEntity companion = this.getMenu().getCompanion();
        this.onClose();
        CompanionScreen.open(companion);
    }

    private static Component armorPieceName(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> Component.translatable("dropzone.equipment_slot.head");
            case CHEST -> Component.translatable("dropzone.equipment_slot.chest");
            case LEGS -> Component.translatable("dropzone.equipment_slot.legs");
            case FEET -> Component.translatable("dropzone.equipment_slot.feet");
            default -> Component.literal(slot.getName());
        };
    }

    private static final int CRAFTING_AREA_X1 = 92;
    private static final int CRAFTING_AREA_Y1 = 9;
    private static final int CRAFTING_AREA_X2 = 175;
    private static final int CRAFTING_AREA_Y2 = 61;

    private static final int PANEL_BACKGROUND_COLOR = 0xFFC6C6C6;

    private static final ResourceLocation HEART_ICON_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final ResourceLocation ARMOR_ICON_SPRITE = ResourceLocation.withDefaultNamespace("hud/armor_full");
    private static final int STATS_ICON_SIZE = 9;
    private static final int STATS_X = CRAFTING_AREA_X1 + 2;
    private static final int STATS_HEALTH_ROW_Y = CRAFTING_AREA_Y1 + 4;
    private static final int STATS_BAR_X = STATS_X + STATS_ICON_SIZE + 3;
    private static final int STATS_BAR_WIDTH = 64;
    private static final int STATS_BAR_HEIGHT = 8;
    private static final int STATS_ARMOR_ROW_Y = STATS_HEALTH_ROW_Y + STATS_BAR_HEIGHT + 6;

    private static final int HEALTH_BAR_BORDER_COLOR = 0xFF000000;
    private static final int HEALTH_BAR_BACKGROUND_COLOR = 0xFF3F3F3F;

    private static final int HEALTH_BAR_HEALTHY_COLOR = 0x00C800;
    private static final int HEALTH_BAR_CRITICAL_COLOR = 0x8B0000;

    private static final int STATS_TEXT_COLOR = 0x404040;

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x + CompanionMenu.COMPANION_PANEL_X, y, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.blit(TEXTURE, x + CompanionMenu.PLAYER_PANEL_X, y, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);

        graphics.blit(
                TEXTURE, x + CompanionMenu.COMPANION_PANEL_X + CompanionMenu.MAINHAND_X, y + CompanionMenu.MAINHAND_Y,
                CompanionMenu.OFFHAND_X, CompanionMenu.OFFHAND_Y, 18, 18
        );
        graphics.fill(
                x + CompanionMenu.COMPANION_PANEL_X + CRAFTING_AREA_X1, y + CRAFTING_AREA_Y1,
                x + CompanionMenu.COMPANION_PANEL_X + CRAFTING_AREA_X2, y + CRAFTING_AREA_Y2,
                PANEL_BACKGROUND_COLOR
        );
        this.renderCompanionStats(graphics, x + CompanionMenu.COMPANION_PANEL_X, y);
        this.renderAccessoryPanel(graphics, x, y);
        this.renderBackpackPanel(graphics, x, y);
        Slot animalTagSlot = this.getMenu().animalTagSlot();
        if (animalTagSlot != null) {
            InventoryPanelPainter.drawSlotFrame(graphics, TEXTURE, x + animalTagSlot.x - 1, y + animalTagSlot.y - 1);
        }

        Player viewer = Minecraft.getInstance().player;
        InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics,
                x + CompanionMenu.COMPANION_PANEL_X + 26, y + 8, x + CompanionMenu.COMPANION_PANEL_X + 75, y + 78,
                30, 0.0625F, this.xMouse, this.yMouse, this.getMenu().getCompanion()
        );
        if (viewer != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics,
                    x + CompanionMenu.PLAYER_PANEL_X + 26, y + 8, x + CompanionMenu.PLAYER_PANEL_X + 75, y + 78,
                    30, 0.0625F, this.xMouse, this.yMouse, viewer
            );
        }
    }

    private void renderCompanionStats(GuiGraphics graphics, int panelX, int panelY) {
        CompanionEntity companion = this.getMenu().getCompanion();
        float health = companion.getHealth();
        float maxHealth = companion.getMaxHealth();

        graphics.blitSprite(HEART_ICON_SPRITE, panelX + STATS_X, panelY + STATS_HEALTH_ROW_Y, STATS_ICON_SIZE, STATS_ICON_SIZE);
        this.renderHealthBar(graphics, panelX + STATS_BAR_X, panelY + STATS_HEALTH_ROW_Y, health, maxHealth);

        int armorValue = companion.getArmorValue();
        graphics.blitSprite(ARMOR_ICON_SPRITE, panelX + STATS_X, panelY + STATS_ARMOR_ROW_Y, STATS_ICON_SIZE, STATS_ICON_SIZE);
        graphics.drawString(
                this.font, Component.translatable("dropzone.screen.inventory.armor_value", armorValue),
                panelX + STATS_BAR_X, panelY + STATS_ARMOR_ROW_Y + 1, STATS_TEXT_COLOR, false
        );
    }

    private void renderHealthBar(GuiGraphics graphics, int barX, int barY, float health, float maxHealth) {
        graphics.fill(barX - 1, barY - 1, barX + STATS_BAR_WIDTH + 1, barY + STATS_BAR_HEIGHT + 1, HEALTH_BAR_BORDER_COLOR);
        graphics.fill(barX, barY, barX + STATS_BAR_WIDTH, barY + STATS_BAR_HEIGHT, HEALTH_BAR_BACKGROUND_COLOR);
        float fraction = maxHealth > 0.0F ? Mth.clamp(health / maxHealth, 0.0F, 1.0F) : 0.0F;
        int filledWidth = Math.round(STATS_BAR_WIDTH * fraction);
        if (filledWidth > 0) {
            graphics.fill(barX, barY, barX + filledWidth, barY + STATS_BAR_HEIGHT, healthBarColor(fraction));
        }
        graphics.drawCenteredString(
                this.font, String.format("%.1f / %.1f", health, maxHealth),
                barX + STATS_BAR_WIDTH / 2, barY, 0xFFFFFF
        );
    }

    private static int healthBarColor(float fraction) {
        fraction = Mth.clamp(fraction, 0.0F, 1.0F);
        int r = Math.round(Mth.lerp(fraction, (HEALTH_BAR_CRITICAL_COLOR >> 16) & 0xFF, (HEALTH_BAR_HEALTHY_COLOR >> 16) & 0xFF));
        int g = Math.round(Mth.lerp(fraction, (HEALTH_BAR_CRITICAL_COLOR >> 8) & 0xFF, (HEALTH_BAR_HEALTHY_COLOR >> 8) & 0xFF));
        int b = Math.round(Mth.lerp(fraction, HEALTH_BAR_CRITICAL_COLOR & 0xFF, HEALTH_BAR_HEALTHY_COLOR & 0xFF));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private int backpackPanelWidth() {
        return PANEL_WIDTH + (this.getMenu().backpackScrollable() ? SCROLL_EXTRA_WIDTH : 0);
    }

    private int backpackPanelHeight() {
        return CompanionMenu.BACKPACK_HEADER_HEIGHT + this.getMenu().backpackVisibleRows() * CompanionMenu.SLOT_PITCH + CompanionMenu.BACKPACK_FOOTER_HEIGHT;
    }

    private boolean insideAccessoryPanel(double mouseX, double mouseY) {
        CompanionMenu menu = this.getMenu();
        return !menu.accessorySlots().isEmpty()
                && mouseX >= this.leftPos + menu.accessoryPanelX() && mouseX < this.leftPos + menu.accessoryPanelX() + menu.accessoryPanelWidth()
                && mouseY >= this.topPos && mouseY < this.topPos + menu.accessoryPanelHeight();
    }

    private boolean insideBackpackPanel(double mouseX, double mouseY) {
        return this.getMenu().backpackPanelShown()
                && mouseX >= this.leftPos && mouseX < this.leftPos + this.backpackPanelWidth()
                && mouseY >= this.topPos + PANEL_HEIGHT && mouseY < this.topPos + PANEL_HEIGHT + this.backpackPanelHeight();
    }

    private void renderAccessoryPanel(GuiGraphics graphics, int x, int y) {
        CompanionMenu menu = this.getMenu();
        if (menu.accessorySlots().isEmpty()) {
            return;
        }
        InventoryPanelPainter.drawPanel(graphics, TEXTURE, x + menu.accessoryPanelX(), y, menu.accessoryPanelWidth(), menu.accessoryPanelHeight());
        for (AccessorySlot slot : menu.accessorySlots()) {
            InventoryPanelPainter.drawSlotFrame(graphics, TEXTURE, x + slot.x - 1, y + slot.y - 1);
        }
    }

    private void renderBackpackPanel(GuiGraphics graphics, int x, int y) {
        CompanionMenu menu = this.getMenu();
        if (!menu.backpackPanelShown()) {
            return;
        }
        InventoryPanelPainter.drawPanel(graphics, TEXTURE, x, y + PANEL_HEIGHT, this.backpackPanelWidth(), this.backpackPanelHeight());
        for (Slot slot : menu.backpackWindowSlots()) {
            if (slot.isActive()) {
                InventoryPanelPainter.drawSlotFrame(graphics, TEXTURE, x + slot.x - 1, y + slot.y - 1);
            }
        }
        if (menu.backpackScrollable()) {
            int trackLeft = x + SCROLL_TRACK_X;
            int trackTop = y + CompanionMenu.BACKPACK_GRID_Y;
            int trackHeight = menu.backpackVisibleRows() * CompanionMenu.SLOT_PITCH;
            graphics.fill(trackLeft, trackTop, trackLeft + SCROLL_TRACK_WIDTH, trackTop + trackHeight, TRACK_BORDER_COLOR);
            graphics.fill(trackLeft + 1, trackTop + 1, trackLeft + SCROLL_TRACK_WIDTH - 1, trackTop + trackHeight - 1, TRACK_FILL_COLOR);
            int travel = trackHeight - 2 - SCROLL_THUMB_HEIGHT;
            int maxRow = CompanionMenu.maxScrollRow(menu.backpackSlotCount());
            int thumbTop = trackTop + 1 + (maxRow == 0 ? 0 : travel * menu.backpackScrollRow() / maxRow);
            graphics.blitSprite(SCROLLER_SPRITE, trackLeft + 1, thumbTop, SCROLL_THUMB_WIDTH, SCROLL_THUMB_HEIGHT);
        }
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        CompanionMenu menu = this.getMenu();
        if (!menu.backpackPanelShown() || !menu.backpackScrollable()) {
            return false;
        }
        int trackLeft = this.leftPos + SCROLL_TRACK_X;
        int trackTop = this.topPos + CompanionMenu.BACKPACK_GRID_Y;
        return mouseX >= trackLeft && mouseX < trackLeft + SCROLL_TRACK_WIDTH
                && mouseY >= trackTop && mouseY < trackTop + menu.backpackVisibleRows() * CompanionMenu.SLOT_PITCH;
    }

    private void scrollToMouse(double mouseY) {
        CompanionMenu menu = this.getMenu();
        int trackTop = this.topPos + CompanionMenu.BACKPACK_GRID_Y;
        int travel = menu.backpackVisibleRows() * CompanionMenu.SLOT_PITCH - 2 - SCROLL_THUMB_HEIGHT;
        double ratio = Mth.clamp((mouseY - trackTop - 1 - SCROLL_THUMB_HEIGHT / 2.0D) / travel, 0.0D, 1.0D);
        this.setScrollRow((int) Math.round(ratio * CompanionMenu.maxScrollRow(menu.backpackSlotCount())));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.overScrollbar(mouseX, mouseY)) {
            this.draggingScrollbar = true;
            this.scrollToMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingScrollbar) {
            this.scrollToMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingScrollbar && button == 0) {
            this.draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        CompanionMenu menu = this.getMenu();
        if (menu.backpackScrollable() && this.insideBackpackPanel(mouseX, mouseY) && scrollY != 0.0D) {
            this.setScrollRow(menu.backpackScrollRow() - (int) Math.signum(scrollY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton)
                && !this.insideAccessoryPanel(mouseX, mouseY)
                && !this.insideBackpackPanel(mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.getMenu().getCarried().isEmpty() && this.hoveredSlot instanceof AccessorySlot slot && !slot.hasItem()) {
            graphics.renderTooltip(this.font, slot.group().name(), mouseX, mouseY);
            return;
        }
        if (this.getMenu().getCarried().isEmpty() && this.hoveredSlot != null && this.hoveredSlot == this.getMenu().animalTagSlot() && !this.hoveredSlot.hasItem()) {
            graphics.renderTooltip(this.font, Component.translatable("dropzone.screen.inventory.animal_tag_slot"), mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    private static final int TITLE_Y = -12;

    private int companionTitleX() {
        int base = CompanionMenu.COMPANION_PANEL_X + 8;
        if (this.topPos + TITLE_Y >= BUTTON_ROW_Y + BUTTON_ROW_HEIGHT) {
            return base;
        }
        int buttonsRight = BUTTON_ROW_X + BACK_BUTTON_WIDTH;
        if (this.getMenu().backpackAvailable()) {
            buttonsRight += BUTTON_ROW_GAP + BACKPACK_BUTTON_WIDTH;
        }
        return Math.max(base, buttonsRight + TITLE_CLEARANCE - this.leftPos);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {

        graphics.drawString(this.font, this.getMenu().getCompanion().getDisplayName(), this.companionTitleX(), TITLE_Y, 0xFFFFFF, false);
        graphics.drawString(this.font, Component.translatable("container.inventory"), CompanionMenu.PLAYER_PANEL_X + 8, TITLE_Y, 0xFFFFFF, false);
        if (this.getMenu().backpackPanelShown()) {
            graphics.drawString(this.font, Component.translatable("dropzone.screen.inventory.backpack"),
                    CompanionMenu.BACKPACK_GRID_X, PANEL_HEIGHT + 6, PANEL_HEADER_TEXT_COLOR, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.xMouse = (float) mouseX;
        this.yMouse = (float) mouseY;

        super.render(graphics, mouseX, mouseY, partialTick);
        for (VisibilityDot dot : this.accessoryDots) {
            dot.render(graphics, mouseX, mouseY, partialTick);
        }
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
