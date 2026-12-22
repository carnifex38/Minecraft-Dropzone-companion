package com.dorosz.dropzone.inventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.compat.AccessorySlotGroup;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class CompanionMenu extends AbstractContainerMenu {

    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_GAP = 8;
    public static final int COMPANION_PANEL_X = 0;
    public static final int PLAYER_PANEL_X = PANEL_WIDTH + PANEL_GAP;

    public static final int ARMOR_X = 8;
    public static final int ARMOR_Y = 8;
    public static final int OFFHAND_X = 77;
    public static final int OFFHAND_Y = 62;
    public static final int ANIMAL_TAG_X = 152;
    public static final int ANIMAL_TAG_Y = 62;
    private static final int CRAFT_GRID_SIZE = 2;
    private static final int CRAFT_GRID_X = 98;
    private static final int CRAFT_GRID_Y = 18;
    private static final int CRAFT_RESULT_X = 154;
    private static final int CRAFT_RESULT_Y = 28;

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
    private static final int BASE_SLOT_COUNT = PLAYER_HOTBAR_START + PLAYER_HOTBAR_SIZE;

    public static final int PANEL_HEIGHT = 166;
    public static final int SLOT_PITCH = 18;

    public static final int ACCESSORY_SLOTS_PER_COLUMN = 8;
    public static final int MAX_ACCESSORY_SLOTS = 48;
    private static final int ACCESSORY_PANEL_GAP = 2;
    private static final int ACCESSORY_PANEL_PADDING = 7;
    private static final int ACCESSORY_GRID_Y = 8;

    public static final int BACKPACK_COLUMNS = 9;
    public static final int BACKPACK_MAX_VISIBLE_ROWS = 6;
    public static final int BACKPACK_WINDOW_SLOTS = BACKPACK_COLUMNS * BACKPACK_MAX_VISIBLE_ROWS;
    public static final int BACKPACK_HEADER_HEIGHT = 17;
    public static final int BACKPACK_FOOTER_HEIGHT = 7;
    public static final int BACKPACK_GRID_X = 8;
    public static final int BACKPACK_GRID_Y = PANEL_HEIGHT + BACKPACK_HEADER_HEIGHT;

    public static final int CLOSE_BACKPACK_PANEL = 0;
    public static final int OPEN_BACKPACK_PANEL = 1;
    public static final int SCROLL_BACKPACK_BASE = 2;

    private record AccessoryPlacement(AccessorySlotGroup group, LiveAccessoryHandler handler, int index) {}

    private final CompanionEntity companion;
    private final boolean clientSide;
    private final List<AccessorySlot> accessorySlots = new ArrayList<>();
    private final List<Slot> backpackWindowSlots = new ArrayList<>();
    @Nullable
    private final Slot animalTagSlot;
    private final int accessoryColumns;
    private final int accessoryStart;
    private final boolean hasBackpackWindow;
    private final Player player;
    private final CraftingContainer craftSlots = new TransientCraftingContainer(this, CRAFT_GRID_SIZE, CRAFT_GRID_SIZE);
    private final ResultContainer resultSlots = new ResultContainer();
    private final int craftResultIndex;
    private final DataSlot backpackSlotCount = DataSlot.standalone();
    private final DataSlot backpackExpanded = DataSlot.standalone();
    private final DataSlot backpackScrollRow = DataSlot.standalone();

    public CompanionMenu(int containerId, Inventory playerInventory, CompanionEntity companion) {
        super(ModMenuTypes.COMPANION_MENU.get(), containerId);
        this.companion = companion;
        this.clientSide = playerInventory.player.level().isClientSide;
        Player player = playerInventory.player;
        this.player = player;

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

        for (int i = 0; i < ARMOR_ORDER.length; i++) {
            EquipmentSlot equipmentSlot = ARMOR_ORDER[i];
            this.addSlot(new LivingEquipmentSlot(
                    playerInventory, player, equipmentSlot,
                    playerArmorContainerIndex(i), PLAYER_PANEL_X + ARMOR_X, ARMOR_Y + i * 18, ARMOR_ICON[i]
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

        this.animalTagSlot = companion.getProfile() == CombatProfile.RANGER
                ? this.addSlot(new AnimalTagSlot(companion.getAnimalTagSlot(), 0, COMPANION_PANEL_X + ANIMAL_TAG_X, ANIMAL_TAG_Y))
                : null;

        this.accessoryStart = this.slots.size();
        this.accessoryColumns = this.addAccessorySlots(companion);
        this.hasBackpackWindow = CompanionBackpacks.isPresent();
        if (this.hasBackpackWindow) {
            this.addBackpackWindowSlots(companion);
        }

        this.craftResultIndex = this.slots.size();
        this.addSlot(new ResultSlot(player, this.craftSlots, this.resultSlots, 0, PLAYER_PANEL_X + CRAFT_RESULT_X, CRAFT_RESULT_Y));
        for (int row = 0; row < CRAFT_GRID_SIZE; row++) {
            for (int col = 0; col < CRAFT_GRID_SIZE; col++) {
                this.addSlot(new Slot(this.craftSlots, col + row * CRAFT_GRID_SIZE, PLAYER_PANEL_X + CRAFT_GRID_X + col * SLOT_PITCH, CRAFT_GRID_Y + row * SLOT_PITCH));
            }
        }

        this.addDataSlot(this.backpackSlotCount);
        this.addDataSlot(this.backpackExpanded);
        this.addDataSlot(this.backpackScrollRow);
        if (!this.clientSide) {
            this.backpackSlotCount.set(this.currentBackpackSlotCount());
        }
    }

    private static int playerArmorContainerIndex(int positionFromHead) {
        return Inventory.INVENTORY_SIZE + ARMOR_ORDER.length - 1 - positionFromHead;
    }

    private int addAccessorySlots(CompanionEntity companion) {
        List<AccessoryPlacement> placements = new ArrayList<>();
        for (AccessorySlotGroup group : CompanionAccessories.slotGroups(companion)) {
            LiveAccessoryHandler handler = new LiveAccessoryHandler(group.stacks());
            for (int index = 0; index < handler.getSlots() && placements.size() < MAX_ACCESSORY_SLOTS; index++) {
                placements.add(new AccessoryPlacement(group, handler, index));
            }
        }
        int columns = (placements.size() + ACCESSORY_SLOTS_PER_COLUMN - 1) / ACCESSORY_SLOTS_PER_COLUMN;
        int panelLeft = -ACCESSORY_PANEL_GAP - (columns * SLOT_PITCH + 2 * ACCESSORY_PANEL_PADDING);
        for (int position = 0; position < placements.size(); position++) {
            AccessoryPlacement placement = placements.get(position);
            int x = panelLeft + ACCESSORY_PANEL_PADDING + 1 + (position / ACCESSORY_SLOTS_PER_COLUMN) * SLOT_PITCH;
            int y = ACCESSORY_GRID_Y + (position % ACCESSORY_SLOTS_PER_COLUMN) * SLOT_PITCH;
            AccessorySlot slot = new AccessorySlot(placement.group(), placement.handler(), placement.index(), x, y);
            this.accessorySlots.add(slot);
            this.addSlot(slot);
        }
        return columns;
    }

    private void addBackpackWindowSlots(CompanionEntity companion) {
        IItemHandlerModifiable handler = this.clientSide
                ? new ItemStackHandler(BACKPACK_WINDOW_SLOTS)
                : new BackpackWindowHandler(companion, this.backpackScrollRow::get);
        for (int window = 0; window < BACKPACK_WINDOW_SLOTS; window++) {
            BackpackWindowSlot slot = new BackpackWindowSlot(
                    handler, window,
                    BACKPACK_GRID_X + (window % BACKPACK_COLUMNS) * SLOT_PITCH,
                    BACKPACK_GRID_Y + (window / BACKPACK_COLUMNS) * SLOT_PITCH,
                    this::windowSlotActive
            );
            this.backpackWindowSlots.add(slot);
            this.addSlot(slot);
        }
    }

    private int currentBackpackSlotCount() {
        return CompanionBackpacks.contents(this.companion).map(IItemHandlerModifiable::getSlots).orElse(0);
    }

    private boolean windowSlotActive(int window) {
        int total = this.backpackSlotCount.get();
        return this.backpackExpanded.get() != 0
                && window / BACKPACK_COLUMNS < visibleRows(total)
                && this.backpackScrollRow.get() * BACKPACK_COLUMNS + window < total;
    }

    public static int visibleRows(int total) {
        return Math.min(BACKPACK_MAX_VISIBLE_ROWS, rowsFor(total));
    }

    public static int maxScrollRow(int total) {
        return Math.max(0, rowsFor(total) - visibleRows(total));
    }

    private static int rowsFor(int total) {
        return (Math.max(total, 0) + BACKPACK_COLUMNS - 1) / BACKPACK_COLUMNS;
    }

    public CompanionEntity getCompanion() {
        return this.companion;
    }

    @Nullable
    public Slot animalTagSlot() {
        return this.animalTagSlot;
    }

    public List<AccessorySlot> accessorySlots() {
        return Collections.unmodifiableList(this.accessorySlots);
    }

    public List<Slot> backpackWindowSlots() {
        return Collections.unmodifiableList(this.backpackWindowSlots);
    }

    public int accessoryPanelWidth() {
        return this.accessoryColumns == 0 ? 0 : this.accessoryColumns * SLOT_PITCH + 2 * ACCESSORY_PANEL_PADDING;
    }

    public int accessoryPanelX() {
        return -ACCESSORY_PANEL_GAP - this.accessoryPanelWidth();
    }

    public int accessoryPanelHeight() {
        int rows = Math.min(ACCESSORY_SLOTS_PER_COLUMN, this.accessorySlots.size());
        return rows == 0 ? 0 : rows * SLOT_PITCH + 2 * ACCESSORY_PANEL_PADDING;
    }

    public boolean backpackAvailable() {
        return this.hasBackpackWindow && this.backpackSlotCount.get() > 0;
    }

    public boolean backpackPanelShown() {
        return this.backpackAvailable() && this.backpackExpanded.get() != 0;
    }

    public int backpackSlotCount() {
        return this.backpackSlotCount.get();
    }

    public int backpackScrollRow() {
        return this.backpackScrollRow.get();
    }

    public int backpackVisibleRows() {
        return visibleRows(this.backpackSlotCount.get());
    }

    public boolean backpackScrollable() {
        return maxScrollRow(this.backpackSlotCount.get()) > 0;
    }

    public void setBackpackPanelLocal(boolean open) {
        this.backpackExpanded.set(open ? 1 : 0);
    }

    public void setBackpackScrollRowLocal(int row) {
        this.backpackScrollRow.set(Math.max(0, Math.min(row, maxScrollRow(this.backpackSlotCount.get()))));
    }

    @Override
    public void broadcastChanges() {
        if (!this.clientSide) {
            int total = this.currentBackpackSlotCount();
            this.backpackSlotCount.set(total);
            if (total == 0) {
                this.backpackExpanded.set(0);
            }
            this.backpackScrollRow.set(Math.min(this.backpackScrollRow.get(), maxScrollRow(total)));
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!this.hasBackpackWindow) {
            return false;
        }
        int total = this.currentBackpackSlotCount();
        if (id == CLOSE_BACKPACK_PANEL) {
            this.backpackExpanded.set(0);
            return true;
        }
        if (id == OPEN_BACKPACK_PANEL) {
            if (total <= 0) {
                return false;
            }
            this.backpackSlotCount.set(total);
            this.backpackExpanded.set(1);
            return true;
        }
        if (id >= SCROLL_BACKPACK_BASE) {
            this.backpackScrollRow.set(Math.min(id - SCROLL_BACKPACK_BASE, maxScrollRow(total)));
            return true;
        }
        return false;
    }

    @Override
    public void slotsChanged(Container container) {
        if (container == this.craftSlots) {
            this.refreshCraftingResult();
        }
    }

    private void refreshCraftingResult() {
        Level level = this.player.level();
        if (level.isClientSide || !(this.player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        CraftingInput input = this.craftSlots.asCraftInput();
        ItemStack output = ItemStack.EMPTY;
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        if (recipe.isPresent() && this.resultSlots.setRecipeUsed(level, serverPlayer, recipe.get())) {
            ItemStack assembled = recipe.get().value().assemble(input, level.registryAccess());
            if (assembled.isItemEnabled(level.enabledFeatures())) {
                output = assembled;
            }
        }
        this.resultSlots.setItem(0, output);
        this.setRemoteSlot(this.craftResultIndex, output);
        serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(this.containerId, this.incrementStateId(), this.craftResultIndex, output));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.resultSlots.clearContent();
        if (!player.level().isClientSide) {
            this.clearContainer(player, this.craftSlots);
        }
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != this.resultSlots && slot.isActive() && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.companion.isAlive()
                && !this.companion.isAwayRecovering()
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

            if (index < PLAYER_INV_START || index >= BASE_SLOT_COUNT) {
                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, BASE_SLOT_COUNT, true)) {
                    return ItemStack.EMPTY;
                }
                if (index == this.craftResultIndex) {
                    slot.onQuickCraft(stackInSlot, result);
                }
            } else if (!this.quickMoveFromPlayerInventory(stackInSlot, index)) {
                return ItemStack.EMPTY;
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
            if (index == this.craftResultIndex) {
                player.drop(stackInSlot, false);
            }
        }
        return result;
    }

    private boolean quickMoveFromPlayerInventory(ItemStack stackInSlot, int index) {
        if (this.animalTagSlot != null && !this.animalTagSlot.hasItem() && this.animalTagSlot.mayPlace(stackInSlot)
                && this.moveItemStackTo(stackInSlot, this.animalTagSlot.index, this.animalTagSlot.index + 1, false)) {
            return true;
        }
        if (!this.accessorySlots.isEmpty()
                && this.moveItemStackTo(stackInSlot, this.accessoryStart, this.accessoryStart + this.accessorySlots.size(), false)) {
            return true;
        }
        EquipmentSlot equipmentSlot = this.companion.getEquipmentSlotForItem(stackInSlot);
        int targetIndex = findEmptyEquipSlot(equipmentSlot);
        if (targetIndex >= 0) {
            return this.moveItemStackTo(stackInSlot, targetIndex, targetIndex + 1, false);
        }
        if (this.backpackPanelShown() && this.moveIntoBackpack(stackInSlot)) {
            return true;
        }
        if (index < PLAYER_HOTBAR_START) {
            return this.moveItemStackTo(stackInSlot, PLAYER_HOTBAR_START, BASE_SLOT_COUNT, false);
        }
        return this.moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_HOTBAR_START, false);
    }

    private boolean moveIntoBackpack(ItemStack stack) {
        Optional<IItemHandlerModifiable> pack = CompanionBackpacks.contents(this.companion);
        if (pack.isEmpty()) {
            return false;
        }
        try {
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(pack.get(), stack.copy(), false);
            if (remainder.getCount() == stack.getCount()) {
                return false;
            }
            stack.setCount(remainder.getCount());
            return true;
        } catch (RuntimeException | LinkageError failure) {
            CompanionBackpacks.fail(failure);
            return false;
        }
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
