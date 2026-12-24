package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.compat.CompanionBodyAnimation;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionWeapons;
import com.dorosz.dropzone.entity.ModEntityTypes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.registry.EntityPatchRegistryEvent;
import yesman.epicfight.gameasset.Armatures;

public final class EpicFightIntegration implements OptionalModIntegration {
    private static final List<String> CLASSES_THE_INTEGRATION_CALLS = List.of(
            "yesman.epicfight.api.event.EpicFightEventHooks",
            "yesman.epicfight.api.event.types.registry.EntityPatchRegistryEvent",
            "yesman.epicfight.api.animation.LivingMotions",
            "yesman.epicfight.api.animation.ServerAnimator",
            "yesman.epicfight.api.animation.types.AttackAnimation",
            "yesman.epicfight.api.animation.types.EntityState",
            "yesman.epicfight.api.utils.AttackResult",
            "yesman.epicfight.gameasset.Animations",
            "yesman.epicfight.gameasset.Armatures",
            "yesman.epicfight.world.capabilities.EpicFightCapabilities",
            "yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch",
            "yesman.epicfight.world.capabilities.item.CapabilityItem",
            "yesman.epicfight.world.capabilities.item.WeaponCapability",
            "yesman.epicfight.world.damagesource.EpicFightDamageSource",
            "yesman.epicfight.world.entity.ai.goal.CombatBehaviors");

    private static volatile boolean companionBodyRegistered;

    private final EpicFightWeaponClassifier classifier = new EpicFightWeaponClassifier();
    private final EpicFightCombatBridge combatBridge = new EpicFightCombatBridge();
    private volatile boolean leavesTheFightingToAnotherMod;

    @Override
    public void activate() {
        for (String className : CLASSES_THE_INTEGRATION_CALLS) {
            requireWithoutInitializing(className);
        }
        EpicFightEventHooks.Registry.ENTITY_PATCH.registerEvent(EpicFightIntegration::registerTheCompanionBody);
        CompanionWeapons.addClassifier(this.classifier);
        CompanionBodyAnimation.takenOverBy(KnownModIds.EPIC_FIGHT);
        this.leavesTheFightingToAnotherMod = CompanionCombat.integration().isPresent();
        if (!this.leavesTheFightingToAnotherMod) {
            CompanionCombat.install(this.combatBridge);
        }
    }

    private static void registerTheCompanionBody(EntityPatchRegistryEvent registry) {
        EntityType<CompanionEntity> companionType = ModEntityTypes.COMPANION.get();
        Armatures.registerEntityTypeArmature(companionType, Armatures.BIPED);
        registry.registerEntityPatch(companionType, EpicFightCompanionPatch::new);
        companionBodyRegistered = true;
    }

    @Override
    public String summary() {
        String body = "companions get an Epic Fight body that stands, walks, runs, falls, floats, climbs, rides, sleeps, swings an arm, draws a bow and raises a shield "
                + "with Epic Fight's animations and staggers when Epic Fight stuns them, keep their own fighting and working goals, "
                + "treat every weapon Epic Fight knows as a melee weapon and stow the shield for the ones it has no one-handed moves for";
        if (this.leavesTheFightingToAnotherMod) {
            return body + ", and leave their attacks to the combat mod that was installed first";
        }
        return body + ", and strike with the attack moves Epic Fight gives a humanoid for the weapon in hand, "
                + "hitting what the weapon passes through except their owner, other companions and bystanders";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("weapon classifier still enabled", !this.classifier.isDisabled());
        if (this.leavesTheFightingToAnotherMod) {
            checks.put("combat bridge left out while another mod drives the fighting", CompanionCombat.integration() != this.combatBridge);
        } else {
            checks.put("combat bridge still enabled", !this.combatBridge.isDisabled());
            checks.put("combat bridge is the installed combat integration", CompanionCombat.integration() == this.combatBridge);
        }
        checks.put("companion body registered with Epic Fight", companionBodyRegistered);
        checks.put("Epic Fight animates the companion's whole body", CompanionBodyAnimation.modAnimatingTheWholeBody().filter(KnownModIds.EPIC_FIGHT::equals).isPresent());
        checks.put("Epic Fight knows the iron sword as a melee weapon", EpicFightWeapons.isMeleeWeapon(new ItemStack(Items.IRON_SWORD)));
        checks.put("Epic Fight leaves the off hand free beside an iron sword", !EpicFightWeapons.occupiesBothHands(new ItemStack(Items.IRON_SWORD)));
        checks.put("Epic Fight does not call a shield a melee weapon", !EpicFightWeapons.isMeleeWeapon(new ItemStack(Items.SHIELD)));
        checks.put("Epic Fight does not call a bow a melee weapon", !EpicFightWeapons.isMeleeWeapon(new ItemStack(Items.BOW)));
        checks.put("Epic Fight does not call a crossbow a melee weapon", !EpicFightWeapons.isMeleeWeapon(new ItemStack(Items.CROSSBOW)));
        checks.put("Epic Fight does not call a chestplate a melee weapon", !EpicFightWeapons.isMeleeWeapon(new ItemStack(Items.IRON_CHESTPLATE)));
        return checks;
    }

    private static void requireWithoutInitializing(String className) {
        try {
            Class.forName(className, false, EpicFightIntegration.class.getClassLoader());
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException("Epic Fight no longer has " + className, missing);
        }
    }
}
