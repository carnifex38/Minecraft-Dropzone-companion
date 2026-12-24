package com.dorosz.dropzone.compat.epicfight;

import net.minecraft.world.item.ItemStack;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.Style;
import yesman.epicfight.world.capabilities.item.WeaponCapability;
import yesman.epicfight.world.capabilities.item.WeaponCategory;

public final class EpicFightWeapons {
    private EpicFightWeapons() {}

    public static CapabilityItem capabilityOf(ItemStack stack) {
        return EpicFightCapabilities.getItemStackCapability(stack);
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        if (!(capabilityOf(stack) instanceof WeaponCapability weapon) || weapon.isEmpty()) {
            return false;
        }
        WeaponCategory category = weapon.getWeaponCategory();
        if (category == CapabilityItem.WeaponCategories.NOT_WEAPON
                || category == CapabilityItem.WeaponCategories.SHIELD
                || category == CapabilityItem.WeaponCategories.RANGED) {
            return false;
        }
        return hasMovesFor(weapon, CapabilityItem.Styles.ONE_HAND) || hasMovesFor(weapon, CapabilityItem.Styles.TWO_HAND);
    }

    public static boolean occupiesBothHands(ItemStack stack) {
        return capabilityOf(stack) instanceof WeaponCapability weapon && !weapon.isEmpty() && !hasMovesFor(weapon, CapabilityItem.Styles.ONE_HAND);
    }

    private static boolean hasMovesFor(WeaponCapability weapon, Style style) {
        return weapon.getMovesetForStyle(style) != null;
    }
}
