package com.dorosz.dropzone.client.gui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.OpenCompanionBackpackPayload;
import com.dorosz.dropzone.network.SetArmorVisibilityPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionInventoryScreen extends AbstractContainerScreen<CompanionMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 166;

    private float xMouse;
    private float yMouse;

    public CompanionInventoryScreen(CompanionMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CompanionMenu.PLAYER_PANEL_X + PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
        this.inventoryLabelY = 10000;
    }

    private static final int VISIBILITY_DOT_SIZE = 7;

    private Button backpackButton;

    @Override
    protected void init() {
        super.init();
        Button backButton = Button.builder(Component.translatable("dropzone.screen.inventory.back"), b -> this.goBack())
                .bounds(4, 4, 50, 14)
                .build();
        this.addRenderableWidget(backButton);

        this.backpackButton = Button.builder(Component.translatable("dropzone.screen.inventory.backpack"), b -> this.openBackpack())
                .bounds(58, 4, 62, 14)
                .build();
        this.addRenderableWidget(this.backpackButton);
        this.refreshBackpackButton();

        CompanionEntity companion = this.getMenu().getCompanion();
        for (int i = 0; i < CompanionMenu.ARMOR_ORDER.length; i++) {
            EquipmentSlot slot = CompanionMenu.ARMOR_ORDER[i];
            int slotX = this.leftPos + CompanionMenu.COMPANION_PANEL_X + CompanionMenu.ARMOR_X;
            int slotY = this.topPos + CompanionMenu.ARMOR_Y + i * 18;

            int dotX = slotX + 18 - VISIBILITY_DOT_SIZE / 2;
            int dotY = slotY - VISIBILITY_DOT_SIZE / 2;
            this.addRenderableWidget(new ArmorVisibilityDot(
                    dotX, dotY, VISIBILITY_DOT_SIZE, armorPieceName(slot),
                    () -> companion.isArmorHidden(slot),
                    hidden -> {
                        companion.setArmorHidden(slot, hidden);
                        PacketDistributor.sendToServer(new SetArmorVisibilityPayload(companion.getId(), slot, hidden));
                    }
            ));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.refreshBackpackButton();
    }

    private void refreshBackpackButton() {
        boolean wearsBackpack = !CompanionBackpacks.worn(this.getMenu().getCompanion()).isEmpty();
        this.backpackButton.visible = wearsBackpack;
        this.backpackButton.active = wearsBackpack;
    }

    private void openBackpack() {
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

    private static final int TITLE_Y = -12;

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {

        graphics.drawString(this.font, this.getMenu().getCompanion().getDisplayName(), CompanionMenu.COMPANION_PANEL_X + 8, TITLE_Y, 0xFFFFFF, false);
        graphics.drawString(this.font, Component.translatable("container.inventory"), CompanionMenu.PLAYER_PANEL_X + 8, TITLE_Y, 0xFFFFFF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.xMouse = (float) mouseX;
        this.yMouse = (float) mouseY;

        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    private static final class ArmorVisibilityDot extends AbstractWidget {
        private static final int BORDER_COLOR = 0xFF000000;
        private static final int SHOWN_COLOR = 0xFFFFFFFF;
        private static final int HIDDEN_COLOR = 0xFF3F3F3F;

        private final BooleanSupplier isHidden;
        private final Consumer<Boolean> onToggle;

        ArmorVisibilityDot(int x, int y, int size, Component narrationName, BooleanSupplier isHidden, Consumer<Boolean> onToggle) {
            super(x, y, size, size, narrationName);
            this.isHidden = isHidden;
            this.onToggle = onToggle;
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean hidden = this.isHidden.getAsBoolean();

            this.setTooltip(Tooltip.create(Component.translatable(
                    hidden ? "dropzone.tooltip.armor_hidden" : "dropzone.tooltip.armor_shown", this.getMessage()
            )));
            guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, BORDER_COLOR);
            guiGraphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, hidden ? HIDDEN_COLOR : SHOWN_COLOR);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (this.active && this.visible && button == 0 && this.isMouseOver(mouseX, mouseY)) {
                this.onToggle.accept(!this.isHidden.getAsBoolean());
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
