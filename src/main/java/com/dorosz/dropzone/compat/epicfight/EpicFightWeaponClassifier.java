package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.WeaponClassifier;
import com.dorosz.dropzone.entity.CompanionWeapons;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;

public final class EpicFightWeaponClassifier implements WeaponClassifier {
    private volatile boolean disabled;

    @Override
    public boolean isMeleeWeapon(ItemStack stack) {
        return this.holdsOf(stack, EpicFightWeapons::isMeleeWeapon);
    }

    @Override
    public boolean occupiesBothHands(ItemStack stack) {
        return this.holdsOf(stack, candidate -> EpicFightWeapons.isMeleeWeapon(candidate) && EpicFightWeapons.occupiesBothHands(candidate));
    }

    public boolean isDisabled() {
        return this.disabled;
    }

    private boolean holdsOf(ItemStack stack, Predicate<ItemStack> rule) {
        if (this.disabled || stack.isEmpty() || CompanionWeapons.isRangedWeapon(stack) || !hasAttackDamage(stack)) {
            return false;
        }
        try {
            return rule.test(stack);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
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
        Dropzone.LOGGER.warn("[dropzone] Epic Fight weapon classification failed and is disabled; companions fall back to vanilla weapon rules", failure);
    }
}
