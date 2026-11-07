package com.dorosz.dropzone.compat.hackersnslashers;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.WeaponClassifier;
import com.dorosz.dropzone.entity.CompanionWeapons;

import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HackersNSlashersWeaponClassifier implements WeaponClassifier {

    private volatile boolean disabled;

    void probe() {
        ItemStack sample = new ItemStack(Items.IRON_SWORD);
        ItemHelper.isMeleeWeapon(sample);
        ItemHelper.isShield(sample);
        ItemHelper.getHandedness(sample);
    }

    @Override
    public boolean isMeleeWeapon(ItemStack stack) {
        if (this.disabled || stack.isEmpty() || !hasAttackDamage(stack)) {
            return false;
        }
        try {
            return ItemHelper.isMeleeWeapon(stack) && !ItemHelper.isShield(stack);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
        }
    }

    @Override
    public boolean occupiesBothHands(ItemStack stack) {
        if (this.disabled || stack.isEmpty() || !hasAttackDamage(stack)) {
            return false;
        }
        try {
            return ItemHelper.getHandedness(stack) == WeaponHandedness.TWO_HANDED;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
        }
    }

    public boolean isDisabled() {
        return this.disabled;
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
        Dropzone.LOGGER.warn("[dropzone] Hackers 'n Slashers weapon classification failed and is disabled; companions fall back to vanilla weapon rules", failure);
    }
}
