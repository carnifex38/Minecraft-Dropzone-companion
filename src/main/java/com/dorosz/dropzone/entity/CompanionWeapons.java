package com.dorosz.dropzone.entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.dorosz.dropzone.compat.WeaponClassifier;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

public final class CompanionWeapons {

    private static final CopyOnWriteArrayList<WeaponClassifier> CLASSIFIERS = new CopyOnWriteArrayList<>();

    private CompanionWeapons() {}

    public static void addClassifier(WeaponClassifier classifier) {
        CLASSIFIERS.addIfAbsent(classifier);
    }

    public static void removeClassifier(WeaponClassifier classifier) {
        CLASSIFIERS.remove(classifier);
    }

    public static List<WeaponClassifier> classifiers() {
        return List.copyOf(CLASSIFIERS);
    }

    private static boolean isVanillaMeleeWeapon(ItemStack stack) {
        return stack.getItem() instanceof SwordItem || stack.getItem() instanceof DiggerItem;
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isVanillaMeleeWeapon(stack)) {
            return true;
        }
        for (WeaponClassifier classifier : CLASSIFIERS) {
            if (classifier.isMeleeWeapon(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isRangedWeapon(ItemStack stack) {
        return stack.getItem() instanceof BowItem;
    }

    public static boolean occupiesBothHands(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (WeaponClassifier classifier : CLASSIFIERS) {
            if (classifier.occupiesBothHands(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean vanillaUpgradeRulesCompare(ItemStack candidate, ItemStack existing) {
        return (candidate.getItem() instanceof SwordItem && existing.getItem() instanceof SwordItem)
                || (candidate.getItem() instanceof DiggerItem && existing.getItem() instanceof DiggerItem);
    }

    public static double attackDamageWith(ItemStack stack, double baseAttackDamage) {
        double[] added = {0.0D};
        double[] multipliedBase = {0.0D};
        double[] multipliedTotal = {1.0D};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (!attribute.is(Attributes.ATTACK_DAMAGE)) {
                return;
            }
            switch (modifier.operation()) {
                case ADD_VALUE -> added[0] += modifier.amount();
                case ADD_MULTIPLIED_BASE -> multipliedBase[0] += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> multipliedTotal[0] *= 1.0D + modifier.amount();
            }
        });
        double afterAdditions = baseAttackDamage + added[0];
        return (afterAdditions + afterAdditions * multipliedBase[0]) * multipliedTotal[0];
    }
}
