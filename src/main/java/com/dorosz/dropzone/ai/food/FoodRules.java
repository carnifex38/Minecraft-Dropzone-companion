package com.dorosz.dropzone.ai.food;

import java.util.Set;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.worksite.FoodListEntry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;

public final class FoodRules {
    private FoodRules() {}

    public static boolean isSafeToEat(CompanionEntity companion, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        FoodProperties food = stack.getFoodProperties(companion);
        if (food == null) {
            return false;
        }
        return !stack.is(Items.CHORUS_FRUIT) && !hasHarmfulEffect(stack, food);
    }

    public static boolean mayBeTakenFromAKitchen(CompanionEntity companion, ItemStack stack, Set<FoodListEntry> keptFood) {
        return isSafeToEat(companion, stack) && !FoodListEntry.anyMatches(keptFood, stack);
    }

    private static boolean hasHarmfulEffect(ItemStack stack, FoodProperties food) {
        for (FoodProperties.PossibleEffect possible : food.effects()) {
            if (possible.effect().getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                return true;
            }
        }
        SuspiciousStewEffects stew = stack.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        if (stew != null) {
            for (SuspiciousStewEffects.Entry entry : stew.effects()) {
                MobEffectInstance effect = entry.createEffectInstance();
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    return true;
                }
            }
        }
        return false;
    }
}
