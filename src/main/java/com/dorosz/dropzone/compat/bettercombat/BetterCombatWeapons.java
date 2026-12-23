package com.dorosz.dropzone.compat.bettercombat;

import java.util.ArrayList;
import java.util.List;

import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.logic.WeaponRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

public final class BetterCombatWeapons {
    public static final double UNARMED_REACH = 3.0D;
    public static final double SHORTEST_REACH = 1.5D;

    private BetterCombatWeapons() {}

    public static WeaponAttributes attributesOf(ItemStack stack) {
        return stack.isEmpty() ? null : WeaponRegistry.getAttributes(stack);
    }

    public static boolean hasAttacks(WeaponAttributes attributes) {
        return attributes != null && attributes.attacks() != null && attributes.attacks().length > 0;
    }

    public static List<WeaponAttributes.Attack> attacksUsableBy(LivingEntity wielder, WeaponAttributes attributes) {
        List<WeaponAttributes.Attack> usable = new ArrayList<>();
        if (!hasAttacks(attributes)) {
            return usable;
        }
        for (WeaponAttributes.Attack attack : attributes.attacks()) {
            if (attack != null && everyConditionHolds(attack.conditions(), wielder)) {
                usable.add(attack);
            }
        }
        return usable;
    }

    public static double reachOf(LivingEntity wielder, WeaponAttributes attributes) {
        if (attributes.attackRange() != 0.0D) {
            return Math.max(SHORTEST_REACH, attributes.attackRange());
        }
        AttributeInstance interactionRange = wielder.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        double unarmed = interactionRange != null ? interactionRange.getValue() : UNARMED_REACH;
        return Math.max(SHORTEST_REACH, unarmed + attributes.rangeBonus());
    }

    public static SoundEvent soundEventOf(WeaponAttributes.Sound sound) {
        if (sound == null || sound.id() == null) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(sound.id());
        return id == null ? null : BuiltInRegistries.SOUND_EVENT.get(id);
    }

    public static String stanceOf(WeaponAttributes attributes) {
        return attributes == null || attributes.pose() == null ? "" : attributes.pose().trim();
    }

    private static boolean everyConditionHolds(WeaponAttributes.Condition[] conditions, LivingEntity wielder) {
        if (conditions == null) {
            return true;
        }
        for (WeaponAttributes.Condition condition : conditions) {
            if (condition != null && !holds(condition, wielder)) {
                return false;
            }
        }
        return true;
    }

    private static boolean holds(WeaponAttributes.Condition condition, LivingEntity wielder) {
        return switch (condition) {
            case NOT_DUAL_WIELDING, MAIN_HAND_ONLY -> true;
            case NO_OFFHAND_ITEM -> wielder.getOffhandItem().isEmpty();
            case OFF_HAND_SHIELD -> wielder.getOffhandItem().getItem() instanceof ShieldItem;
            case MOUNTED -> wielder.isPassenger();
            case NOT_MOUNTED -> !wielder.isPassenger();
            default -> false;
        };
    }
}
