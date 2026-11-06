package com.dorosz.dropzone.compat;

import net.minecraft.world.item.ItemStack;

public interface WeaponClassifier {

    boolean isMeleeWeapon(ItemStack stack);

    boolean occupiesBothHands(ItemStack stack);
}
