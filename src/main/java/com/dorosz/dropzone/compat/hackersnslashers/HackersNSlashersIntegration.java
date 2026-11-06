package com.dorosz.dropzone.compat.hackersnslashers;

import java.util.LinkedHashMap;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionWeapons;

import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.minecraft.resources.ResourceLocation;

public final class HackersNSlashersIntegration implements OptionalModIntegration {

    public static final ResourceLocation COMPANION_ENTITY_ID = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion");
    public static final ResourceLocation SLASH_MOVE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/slash");
    public static final ResourceLocation BACKSLASH_MOVE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/backslash");
    public static final ResourceLocation POWER_SLASH_MOVE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/power_slash");
    public static final ResourceLocation JUMP_SLASH_MOVE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/jump_slash");
    public static final ResourceLocation CHARGED_SLASH_MOVE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/charged_slash");

    private final HackersNSlashersWeaponClassifier classifier = new HackersNSlashersWeaponClassifier();
    private final HackersNSlashersCombatBridge combatBridge = new HackersNSlashersCombatBridge();

    @Override
    public void activate() {
        this.classifier.probe();
        this.combatBridge.probe();
        CompanionWeapons.addClassifier(this.classifier);
        CompanionCombat.install(this.combatBridge);
    }

    @Override
    public String summary() {
        return "companions treat every Hackers 'n Slashers melee weapon style as a melee weapon, compare them by attack damage, stow the shield for two-handed styles, "
                + "parry into a stagger and riposte, and swing with its animated combos while enable_experimental_mob_combat is on";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("weapon classifier still enabled", !this.classifier.isDisabled());
        checks.put("combat bridge still enabled", !this.combatBridge.isDisabled());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(COMPANION_ENTITY_ID);
        checks.put("companion mob_behavior_override loaded", override != null);
        checks.put("companion override keeps true sight", override != null && Boolean.TRUE.equals(override.perception.hasTrueSight));
        checks.put("companion override sees all around", override != null && Integer.valueOf(360).equals(override.perception.fieldOfView));
        checks.put("companion override opts out of threat retargeting", override != null && Boolean.FALSE.equals(override.perception.canSwitchTargets));
        checks.put("companion override has a three-step one-handed combo", override != null && override.combat != null && override.combat.oneHandedSingle.size() == 3);
        checks.put("companion override has a three-step two-handed combo", override != null && override.combat != null && override.combat.twoHanded.size() == 3);
        checks.put("companion override has a jump attack entry",
                override != null && override.combat != null && override.combat.overrides.getOrDefault(HackersNSlashersCombatBridge.JUMP_ATTACK_MOVESET_KEY, java.util.List.of()).size() == 1);
        checks.put("companion slash move loaded", MoveDefinitionLoader.INSTANCE.hasMove(SLASH_MOVE));
        checks.put("companion backslash move loaded", MoveDefinitionLoader.INSTANCE.hasMove(BACKSLASH_MOVE));
        checks.put("companion power slash move loaded", MoveDefinitionLoader.INSTANCE.hasMove(POWER_SLASH_MOVE));
        checks.put("companion jump slash move loaded", MoveDefinitionLoader.INSTANCE.hasMove(JUMP_SLASH_MOVE));
        checks.put("companion override has a charged attack entry",
                override != null && override.combat != null && override.combat.overrides.getOrDefault(HackersNSlashersCombatBridge.CHARGED_ATTACK_MOVESET_KEY, java.util.List.of()).size() == 1);
        checks.put("companion charged slash move loaded", MoveDefinitionLoader.INSTANCE.hasMove(CHARGED_SLASH_MOVE));
        return checks;
    }
}
