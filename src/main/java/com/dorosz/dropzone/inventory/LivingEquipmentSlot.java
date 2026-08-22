package com.dorosz.dropzone.inventory;

import javax.annotation.Nullable;

import com.mojang.datafixers.util.Pair;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Our own equivalent of vanilla's ArmorSlot (net.minecraft.world.inventory.ArmorSlot) - mod
 * code can't extend it directly since it's package-private, confirmed by reading it. Behavior
 * mirrors it line-for-line for the 4 armor slots (setByPlayer -> onEquipItem, max stack 1,
 * type-restricted mayPlace, empty-icon overlay), and mirrors vanilla's own offhand Slot (a
 * plain anonymous Slot with no mayPlace override at all) for mainhand/offhand.
 *
 * Generic over both the owner LivingEntity and the backing Container, not just CompanionEntity
 * - CompanionMenu uses it both for the companion's own equipment (backed by
 * EquipmentSlotContainer, since a Mob's equipment isn't itself indexable as a Container) and
 * for the interacting player's own armor/offhand (backed directly by their real Inventory,
 * which already exposes armor at container indices 36-39 and offhand at 40 - the same indices
 * vanilla's own InventoryMenu uses, verified by reading it directly - so the player's side
 * needs no wrapper Container at all, just this Slot pointed at the right index).
 */
public class LivingEquipmentSlot extends Slot {
    private final LivingEntity owner;
    private final EquipmentSlot equipmentSlot;
    @Nullable
    private final ResourceLocation emptyIcon;

    public LivingEquipmentSlot(
            Container container, LivingEntity owner, EquipmentSlot equipmentSlot, int index, int x, int y, @Nullable ResourceLocation emptyIcon
    ) {
        super(container, index, x, y);
        this.owner = owner;
        this.equipmentSlot = equipmentSlot;
        this.emptyIcon = emptyIcon;
    }

    @Override
    public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
        // Fires the same equip sound/logic vanilla's own equip flow does (LivingEntity.
        // onEquipItem - plays the item's equip sound when a genuinely different item is put
        // on, no-ops on an empty-to-empty no-change). Must run before super.setByPlayer(),
        // matching ArmorSlot's own ordering exactly.
        this.owner.onEquipItem(this.equipmentSlot, oldStack, newStack);
        super.setByPlayer(newStack, oldStack);
    }

    @Override
    public int getMaxStackSize() {
        // Armor is always max-1-per-slot in vanilla (ArmorSlot.getMaxStackSize()); mainhand/
        // offhand keep whatever the held item's own real max stack size is - matches vanilla's
        // own hotbar/offhand slots, which have no such override at all.
        return this.equipmentSlot.isArmor() ? 1 : super.getMaxStackSize();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        // Only the 4 armor slots are type-restricted (ArmorSlot.mayPlace) - mainhand/offhand
        // accept anything, matching vanilla's own offhand Slot, which has no mayPlace override
        // at all (unrestricted is the Slot base class's own default).
        return this.equipmentSlot.isArmor() ? this.equipmentSlot == this.owner.getEquipmentSlotForItem(stack) : super.mayPlace(stack);
    }

    @Nullable
    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
        // InventoryMenu.BLOCK_ATLAS and its EMPTY_ARMOR_SLOT_* constants are real public
        // fields on vanilla InventoryMenu (confirmed by reading it directly) - reused here by
        // direct reference rather than redeclared, same "point at vanilla's own asset, ship
        // nothing new" approach CompanionRenderer already established for the skin texture.
        return this.emptyIcon != null ? Pair.of(InventoryMenu.BLOCK_ATLAS, this.emptyIcon) : super.getNoItemIcon();
    }
}
