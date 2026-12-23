package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.compat.bettercombat.BetterCombatWeapons;

import net.bettercombat.BetterCombatMod;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.api.component.BetterCombatDataComponents;
import net.bettercombat.config.ServerConfig;
import net.bettercombat.logic.TargetHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class BetterCombatGameTestSupport {
    static final String TWO_HANDED_SWORD_PRESET = "bettercombat:claymore";
    static final String SPEAR_PRESET = "bettercombat:spear";
    static final String DAGGER_PRESET = "bettercombat:dagger";

    private BetterCombatGameTestSupport() {}

    static ItemStack withPreset(Item item, String presetId) {
        ItemStack stack = new ItemStack(item);
        stack.set(BetterCombatDataComponents.WEAPON_PRESET_ID, ResourceLocation.parse(presetId));
        return stack;
    }

    static List<String> attackAnimationsOf(ItemStack weapon) {
        List<String> animations = new ArrayList<>();
        WeaponAttributes attributes = BetterCombatWeapons.attributesOf(weapon);
        if (BetterCombatWeapons.hasAttacks(attributes)) {
            for (WeaponAttributes.Attack attack : attributes.attacks()) {
                animations.add(attack.animation());
            }
        }
        return animations;
    }

    static double damageMultiplierOf(ItemStack weapon, int attackIndex) {
        return BetterCombatWeapons.attributesOf(weapon).attacks()[attackIndex].damageMultiplier();
    }

    static boolean crowdedSwingsAreWeakened() {
        ServerConfig settings = BetterCombatMod.config;
        return settings.allow_reworked_sweeping
                && settings.reworked_sweeping_maximum_damage_penalty > 0.0F
                && settings.reworked_sweeping_extra_target_count > 0;
    }

    static boolean aPlayersWideSwingMayCatch(Player attacker, Entity bystander) {
        return TargetHelper.isHitAllowed(false, TargetHelper.getRelation(attacker, bystander));
    }

    static boolean aPlayersAimedHitMayLandOn(Player attacker, Entity target) {
        return TargetHelper.isHitAllowed(true, TargetHelper.getRelation(attacker, target));
    }
}
