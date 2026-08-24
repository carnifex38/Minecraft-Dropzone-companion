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

/**
 * The companion's real drag-and-drop equipment + storage screen - built as two side-by-side
 * copies of vanilla's own real inventory-screen layout (character preview + armor column +
 * offhand + inventory grid, at vanilla's own exact pixel coordinates, verified by reading
 * InventoryMenu/InventoryScreen directly), one for the companion (left), one for the
 * interacting player (right) - per Peter's explicit request to show "the same menu... for
 * both characters."
 *
 * The companion's "main inventory + hotbar" area (the same screen-space the player's own
 * panel uses for its own inventory) is backed by CompanionEntity's own SimpleContainer, NOT
 * its equipment - genuinely separate storage, per Peter's own framing: the hotbar section is
 * reserved for a future combat-AI pass to read weapon/tool candidates from when deciding to
 * swap what's equipped (that decision logic is explicitly NOT built here, only the storage +
 * a clear index range for it to read later - see CompanionEntity.HOTBAR_SIZE), the main
 * section is just "hold whatever the player hands you," no AI significance.
 *
 * The one deliberate equipment-panel asymmetry: the companion has an extra MAINHAND slot the
 * player's own armor doesn't. This isn't a style mismatch, it's a real functional difference -
 * a player's mainhand is whatever's selected in their hotbar, not a separate GUI slot (vanilla's
 * own InventoryMenu has none either), but a companion has no hotbar-selection concept for its
 * OWN equipped weapon, so it needs a real fixed slot for the player to set it.
 *
 * Slot index layout: 0-5 = companion equipment (mainhand, offhand, head, chest, legs, feet),
 * 6-32 = companion main inventory (27), 33-41 = companion hotbar (9), 42-46 = player's own
 * armor+offhand (head, chest, legs, feet, offhand - this project's own slot-index order,
 * distinct from the real container indices their backing Inventory uses internally, 36-40 per
 * vanilla's own InventoryMenu - both are correct, just two different index spaces: menu-slot
 * position vs. container index), 47-73 = player main inventory (27), 74-82 = player hotbar (9).
 */
public class CompanionMenu extends AbstractContainerMenu {
    // Real vanilla InventoryMenu/InventoryScreen pixel layout, verified by reading both
    // directly - reused here at two different X offsets rather than re-derived. A single
    // panel's own native width/height (InventoryScreen never overrides AbstractContainerScreen's
    // 176x166 defaults).
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 166;
    private static final int PANEL_GAP = 8;
    public static final int COMPANION_PANEL_X = 0;
    public static final int PLAYER_PANEL_X = PANEL_WIDTH + PANEL_GAP;

    // Widened to public (from private) so CompanionInventoryScreen (a different package) can
    // position its own extra widgets - the armor-slot-box fix for MAINHAND and the per-armor-
    // piece "Hide" checkboxes - at these exact same coordinates without redeclaring them.
    public static final int ARMOR_X = 8;
    public static final int ARMOR_Y = 8; // + row*18, rows top->bottom are HEAD,CHEST,LEGS,FEET
    public static final int OFFHAND_X = 77;
    public static final int OFFHAND_Y = 62;
    // Not a vanilla position - there's no player-side equivalent, see the class doc comment for
    // why the companion needs this slot at all. Placed where vanilla's own crafting grid would
    // otherwise sit (unused here - the companion doesn't craft), one row above the offhand slot
    // so it reads as "the companion's other hand," not a stray addition.
    public static final int MAINHAND_X = 77;
    public static final int MAINHAND_Y = 44;
    private static final int MAIN_INV_X = 8;
    private static final int MAIN_INV_Y = 84; // + row*18
    private static final int HOTBAR_X = 8;
    private static final int HOTBAR_Y = 142;

    public static final EquipmentSlot[] ARMOR_ORDER = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] ARMOR_ICON = {
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS
    };
    // item/empty_slot_sword.png is a real vanilla icon (used elsewhere for weapon-shaped empty
    // crafting slots) - reused by direct reference the same way CompanionRenderer reuses the
    // player skin texture, no new asset.
    private static final ResourceLocation EMPTY_SLOT_SWORD = ResourceLocation.withDefaultNamespace("item/empty_slot_sword");

    // Slot index ranges - see the class doc comment for the full layout.
    private static final int COMPANION_EQUIP_COUNT = 6;
    private static final int COMPANION_INV_START = COMPANION_EQUIP_COUNT;
    private static final int COMPANION_INV_SIZE = CompanionEntity.MAIN_INV_SIZE; // 27
    private static final int COMPANION_HOTBAR_START = COMPANION_INV_START + COMPANION_INV_SIZE;
    private static final int COMPANION_HOTBAR_SIZE = CompanionEntity.HOTBAR_SIZE; // 9
    private static final int PLAYER_ARMOR_START = COMPANION_HOTBAR_START + COMPANION_HOTBAR_SIZE;
    private static final int PLAYER_ARMOR_COUNT = 5; // 4 armor + offhand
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

        // --- Companion panel (left) ---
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
        // Companion's own storage - same screen position the player's own main-inv/hotbar sits
        // at on the right panel, just backed by CompanionEntity's SimpleContainer instead of
        // the player's Inventory. Plain unrestricted Slots (any item allowed) - no mayPlace
        // restriction the way equip slots have, this is general cargo.
        //
        // Container-index mapping fixed here (was backwards): CompanionEntity's own
        // SimpleContainer reserves indices 0..HOTBAR_SIZE-1 as "hotbar" (see its own doc
        // comment/constants - every hotbar-reading scan in CompanionEntity/ai.combat, e.g.
        // trySwapToWeaponOfCategory() and selectArrow(), relies on that exact range). The
        // visual 3-row grid below is the MAIN inventory, so it's offset past the hotbar range;
        // the visual bottom row is the real hotbar, so it maps to 0..HOTBAR_SIZE-1 directly.
        // Originally wired the other way around (grid -> 0..26, visual hotbar row ->
        // MAIN_INV_SIZE+col) - meant anything placed in the row that visually looks like a
        // hotbar was actually landing in what the game logic treats as plain cargo, invisible
        // to every hotbar-scanning method. Caught via Peter's own in-game test: weapon-category
        // switching never found a bow he'd placed in that bottom row.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(companion.getInventory(), CompanionEntity.HOTBAR_SIZE + col + row * 9, COMPANION_PANEL_X + MAIN_INV_X + col * 18, MAIN_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(companion.getInventory(), col, COMPANION_PANEL_X + HOTBAR_X + col * 18, HOTBAR_Y));
        }

        // --- Player panel (right) - real Inventory container indices, matching vanilla's own
        // InventoryMenu exactly (36=feet,37=legs,38=chest,39=head,40=offhand). ---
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
                // From a companion equip slot - dump into the player's own general inventory
                // (not their armor - taking gear off the companion shouldn't auto-equip it onto
                // the player).
                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < PLAYER_ARMOR_START) {
                // From the companion's own storage (main inv or hotbar) - send back to the
                // player's general inventory, same "shift-click moves to the other panel"
                // convention as everywhere else in this menu.
                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < PLAYER_INV_START) {
                // From the player's own armor/offhand - unequip into their general inventory.
                if (!this.moveItemStackTo(stackInSlot, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // From the player's own inventory/hotbar - try auto-equipping into a matching
                // EMPTY slot, companion first (equipping the companion is this whole screen's
                // actual purpose), then the player's own matching slot, before falling back to
                // ordinary inv<->hotbar shuffling. Deliberately does NOT auto-route to either
                // side's MAINHAND (same reasoning as before - getEquipmentSlotForItem() falls
                // back to MAINHAND for basically any non-armor/offhand item, and vanilla's own
                // quickMoveStack has no MAINHAND branch for exactly that reason), and does NOT
                // auto-route general items into the companion's storage either - that's a
                // manual-drag action (Peter's own framing was "if the player just wants them to
                // hold things," not "shift-click dumps everything onto the companion").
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

    /** Companion's matching slot first (this screen's whole purpose), then the player's own,
     *  else -1 (falls through to ordinary inventory shuffling). Never MAINHAND - see the
     *  comment above where this is called. */
    private int findEmptyEquipSlot(@Nullable EquipmentSlot equipmentSlot) {
        if (equipmentSlot == null || equipmentSlot == EquipmentSlot.MAINHAND) {
            return -1;
        }
        // Companion equip slots: 0=mainhand, 1=offhand, 2-5=ARMOR_ORDER (head/chest/legs/feet).
        // Player armor slots: PLAYER_ARMOR_START+(0-3)=ARMOR_ORDER, PLAYER_ARMOR_START+4=offhand
        // - same relative construction order, added in the constructor above, just starting
        // from PLAYER_ARMOR_START instead of 1.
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

    /** ARMOR_ORDER index for an armor-type EquipmentSlot, or 0 for OFFHAND (offhand is handled
     *  by its caller separately - this only needs to disambiguate the 4 armor pieces). */
    private static int indexOf(EquipmentSlot equipmentSlot) {
        for (int i = 0; i < ARMOR_ORDER.length; i++) {
            if (ARMOR_ORDER[i] == equipmentSlot) {
                return i;
            }
        }
        return 0;
    }
}
