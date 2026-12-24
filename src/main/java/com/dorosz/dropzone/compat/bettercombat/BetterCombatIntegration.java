package com.dorosz.dropzone.compat.bettercombat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionWeapons;

import net.bettercombat.BetterCombatMod;
import net.bettercombat.api.WeaponAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class BetterCombatIntegration implements OptionalModIntegration {
    private static final List<String> CLASSES_THE_INTEGRATION_CALLS = List.of(
            "net.bettercombat.BetterCombatMod",
            "net.bettercombat.config.ServerConfig",
            "net.bettercombat.logic.WeaponRegistry",
            "net.bettercombat.logic.TargetHelper",
            "net.bettercombat.api.WeaponAttributes");

    private final BetterCombatWeaponClassifier classifier = new BetterCombatWeaponClassifier();
    private final BetterCombatCombatBridge combatBridge = new BetterCombatCombatBridge();
    private final boolean leavesTheFightingToAnotherMod;

    public BetterCombatIntegration(boolean leavesTheFightingToAnotherMod) {
        this.leavesTheFightingToAnotherMod = leavesTheFightingToAnotherMod;
    }

    @Override
    public void activate() {
        for (String className : CLASSES_THE_INTEGRATION_CALLS) {
            requireWithoutInitializing(className);
        }
        BetterCombatCompanionRelations.register();
        CompanionWeapons.addClassifier(this.classifier);
        if (this.leavesTheFightingToAnotherMod) {
            return;
        }
        CompanionCombat.install(this.combatBridge);
        this.combatBridge.listenToServerTicks();
    }

    @Override
    public String summary() {
        if (this.leavesTheFightingToAnotherMod) {
            return "companions treat every weapon Better Combat gives attacks to as a melee weapon and stow the shield for its two-handed weapons, "
                    + "are spared by a player's wide swing while their owner is away, "
                    + "and leave their own attacks to the mod that animates their whole body";
        }
        return "companions treat every weapon Better Combat gives attacks to as a melee weapon, stow the shield for its two-handed weapons, reach as far as the weapon does, "
                + "swing through the weapon's combo with each attack's wind-up, damage and sound, strike every enemy inside a wide swing, "
                + "and are spared by a player's wide swing while their owner is away";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("weapon classifier still enabled", !this.classifier.isDisabled());
        if (this.leavesTheFightingToAnotherMod) {
            checks.put("combat bridge left out while another mod animates the whole body", CompanionCombat.integration() != this.combatBridge);
            checks.put("combat bridge not listening to server ticks", !this.combatBridge.isListeningToServerTicks());
        } else {
            checks.put("combat bridge still enabled", !this.combatBridge.isDisabled());
            checks.put("combat bridge is the installed combat integration", CompanionCombat.integration() == this.combatBridge);
            checks.put("combat bridge listening to server ticks", this.combatBridge.isListeningToServerTicks());
        }
        checks.put("companion relation rule registered with Better Combat", BetterCombatCompanionRelations.isRegistered());
        checks.put("Better Combat server settings loaded", BetterCombatMod.config != null);
        WeaponAttributes ironSword = BetterCombatWeapons.attributesOf(new ItemStack(Items.IRON_SWORD));
        checks.put("the iron sword has Better Combat attacks", BetterCombatWeapons.hasAttacks(ironSword));
        checks.put("every iron sword attack names an animation", BetterCombatWeapons.hasAttacks(ironSword) && everyAttackNamesAnAnimation(ironSword));
        checks.put("every iron sword attack has a registered swing sound", BetterCombatWeapons.hasAttacks(ironSword) && everyAttackHasARegisteredSwingSound(ironSword));
        return checks;
    }

    private static boolean everyAttackHasARegisteredSwingSound(WeaponAttributes attributes) {
        for (WeaponAttributes.Attack attack : attributes.attacks()) {
            if (attack == null || BetterCombatWeapons.soundEventOf(attack.swingSound()) == null) {
                return false;
            }
        }
        return true;
    }

    private static boolean everyAttackNamesAnAnimation(WeaponAttributes attributes) {
        for (WeaponAttributes.Attack attack : attributes.attacks()) {
            if (attack == null || attack.animation() == null || attack.animation().isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static void requireWithoutInitializing(String className) {
        try {
            Class.forName(className, false, BetterCombatIntegration.class.getClassLoader());
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException("Better Combat no longer has " + className, missing);
        }
    }
}
