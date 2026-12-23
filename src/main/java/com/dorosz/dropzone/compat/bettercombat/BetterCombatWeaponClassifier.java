package com.dorosz.dropzone.compat.bettercombat;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.WeaponClassifier;
import com.dorosz.dropzone.entity.CompanionWeapons;

import net.bettercombat.api.WeaponAttributes;
import net.minecraft.world.item.ItemStack;

public final class BetterCombatWeaponClassifier implements WeaponClassifier {
    private volatile boolean disabled;

    @Override
    public boolean isMeleeWeapon(ItemStack stack) {
        return this.attackingAttributesOf(stack) != null;
    }

    @Override
    public boolean occupiesBothHands(ItemStack stack) {
        WeaponAttributes attributes = this.attackingAttributesOf(stack);
        return attributes != null && attributes.isTwoHanded();
    }

    public boolean isDisabled() {
        return this.disabled;
    }

    private WeaponAttributes attackingAttributesOf(ItemStack stack) {
        if (this.disabled || stack.isEmpty() || CompanionWeapons.isRangedWeapon(stack) || !hasAttackDamage(stack)) {
            return null;
        }
        try {
            WeaponAttributes attributes = BetterCombatWeapons.attributesOf(stack);
            return BetterCombatWeapons.hasAttacks(attributes) ? attributes : null;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return null;
        }
    }

    private static boolean hasAttackDamage(ItemStack stack) {
        return CompanionWeapons.attackDamageWith(stack, 0.0D) > 0.0D;
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        CompanionWeapons.removeClassifier(this);
        Dropzone.LOGGER.warn("[dropzone] Better Combat weapon classification failed and is disabled; companions fall back to vanilla weapon rules", failure);
    }
}
