package com.dorosz.dropzone.inventory;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class CompanionMenu extends AbstractContainerMenu {

    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 166;
    private static final int PANEL_GAP = 8;
    public static final int COMPANION_PANEL_X = 0;
    public static final int PLAYER_PANEL_X = PANEL_WIDTH + PANEL_GAP;

    public static final int ARMOR_X = 8;
    public static final int ARMOR_Y = 8;
    public static final int OFFHAND_X = 77;
    public static final int OFFHAND_Y = 62;

    public static final int MAINHAND_X = 77;
    public static final int MAINHAND_Y = 44;
    private static final int MAIN_INV_X = 8;
    private static final int MAIN_INV_Y = 84;
    private static final int HOTBAR_X = 8;
    private static final int HOTBAR_Y = 142;

    public static final EquipmentSlot[] ARMOR_ORDER = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] ARMOR_ICON = {
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS
    };

    private static final ResourceLocation EMPTY_SLOT_SWORD = ResourceLocation.withDefaultNamespace("item/empty_slot_sword");

    private static final int COMPANION_EQUIP_COUNT = 6;
    private static final int COMPANION_INV_START = COMPANION_EQUIP_COUNT;
    private static final int COMPANION_INV_SIZE = CompanionEntity.MAIN_INV_SIZE;
    private static final int COMPANION_HOTBAR_START = COMPANION_INV_START + COMPANION_INV_SIZE;
    private static final int COMPANION_HOTBAR_SIZE = CompanionEntity.HOTBAR_SIZE;
    private static final int PLAYER_ARMOR_START = COMPANION_HOTBAR_START + COMPANION_HOTBAR_SIZE;
    private static final int PLAYER_ARMOR_COUNT = 5;
    private static final int PLAYER_INV_START = PLAYER_ARMOR_START + PLAYER_ARMOR_COUNT;
    private static final int PLAYER_INV_SIZE = 27;
    private static final int PLAYER_HOTBAR_START = PLAYER_INV_START + PLAYER_INV_SIZE;
    private static final int PLAYER_HOTBAR_SIZE = 9;
    private static final int TOTAL_SLOTS = PLAYER_HOTBAR_START + PLAYER_HOTBAR_SIZE;

    private final CompanionEntity companion;

    public CompanionMenu(int containerId, Inventory playerInventory, CompanionEntity companion) {
        super(ModMenuTypes.COMPANION_MENU.get(), containerId);
        this.companion = companion;
        Player player = playerInventory.player;

        this.addSlot(new LivingEquipmentSlot(
                new EquipmentSlotContainer(companion, EquipmentSlot.MAINHAND), companion, EquipmentSlot.MAINHAND,
                0, COMPANION_PANEL_X + MAINHAND_X, MAINHAND_Y, EMPTY_SLOT_SWORD
        ));
        this.addSlot(new LivingEquipmentSlot(
                new EquipmentSlotContainer(companion, EquipmentSlot.OFFHAND), companion, EquipmentSlot.OFFHAND,
                0, COMPANION_PANEL_X + OFFHAND_X, OFFHAND_Y, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD
        ));
        for (int i = 0; i < ARMOR_ORDER.length; i++) {
            EquipmentSlot equipmentSlot = ARMOR_ORDER[i];
            this.addSlot(new LivingEquipmentSlot(
                    new EquipmentSlotContainer(companion, equipmentSlot), companion, equipmentSlot,
                    0, COMPANION_PANEL_X + ARMOR_X, ARMOR_Y + i * 18, ARMOR_ICON[i]
            ));
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(companion.getInventory(), CompanionEntity.HOTBAR_SIZE + col + row * 9, COMPANION_PANEL_X + MAIN_INV_X + col * 18, MAIN_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(companion.getInventory(), col, COMPANION_PANEL_X + HOTBAR_X + col * 18, HOTBAR_Y));
        }

        int[] playerArmorContainerIndex = {36, 37, 38, 39};
        for (int i = 0; i < ARMOR_ORDER.length; i++) {
            EquipmentSlot equipmentSlot = ARMOR_ORDER[i];
            this.addSlot(new LivingEquipmentSlot(
                    playerInventory, player, equipmentSlot,
                    playerArmorContainerIndex[i], PLAYER_PANEL_X + ARMOR_X, ARMOR_Y + i * 18, ARMOR_ICON[i]
            ));
        }
        this.addSlot(new LivingEquipmentSlot(
                playerInventory, player, EquipmentSlot.OFFHAND,
                40, PLAYER_PANEL_X + OFFHAND_X, OFFHAND_Y, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD
        ));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, PLAYER_PANEL_X + MAIN_INV_X + col * 18, MAIN_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, PLAYER_PANEL_X + HOTBAR_X + col * 18, HOTBAR_Y));
        }
    }

    public CompanionEntity getCompanion() {
        return this.companion;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.companion.isAlive()
                && this.companion.isOwnedBy(player)
                && player.canInteractWithEntity(this.companion, 4.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();

            if (index < COMPANION_EQUIP_COUNT) {

                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < PLAYER_ARMOR_START) {

                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < PLAYER_INV_START) {

                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else {

                EquipmentSlot equipmentSlot = this.companion.getEquipmentSlotForItem(stackInSlot);
                int targetIndex = findEmptyEquipSlot(equipmentSlot);
                if (targetIndex >= 0) {
                    if (!this.moveItemStackTo(stackInSlot, targetIndex, targetIndex + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < PLAYER_HOTBAR_START) {
                    if (!this.moveItemStackTo(stackInSlot, PLAYER_HOTBAR_START, TOTAL_SLOTS, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_HOTBAR_START, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stackInSlot.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stackInSlot);
        }
        return result;
    }

    private int findEmptyEquipSlot(@Nullable EquipmentSlot equipmentSlot) {
        if (equipmentSlot == null || equipmentSlot == EquipmentSlot.MAINHAND) {
            return -1;
        }

        int companionIndex = equipmentSlot == EquipmentSlot.OFFHAND ? 1 : 2 + indexOf(equipmentSlot);
        if (!this.slots.get(companionIndex).hasItem()) {
            return companionIndex;
        }
        int playerIndex = equipmentSlot == EquipmentSlot.OFFHAND ? PLAYER_ARMOR_START + 4 : PLAYER_ARMOR_START + indexOf(equipmentSlot);
        if (!this.slots.get(playerIndex).hasItem()) {
            return playerIndex;
        }
        return -1;
    }

    private static int indexOf(EquipmentSlot equipmentSlot) {
        for (int i = 0; i < ARMOR_ORDER.length; i++) {
            if (ARMOR_ORDER[i] == equipmentSlot) {
                return i;
            }
        }
        return 0;
    }
}
