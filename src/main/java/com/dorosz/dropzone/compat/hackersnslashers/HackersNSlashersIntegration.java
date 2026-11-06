package com.dorosz.dropzone.compat.hackersnslashers;

import java.util.LinkedHashMap;
import java.util.List;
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
    public static final List<String> COMPANION_MOVES = List.of(
            "sword_leftswing", "sword_rightswing", "sword_thrust",
            "greatsword_leftswing", "greatsword_rightswing", "greatsword_thrust",
            "smash_rightswing", "smash_leftswing", "smash_thrust",
            "trident_thrust", "trident_strong_thrust",
            "jump_slam");
    public static final String MACE_MOVESET_KEY = "minecraft:mace";
    public static final String TRIDENT_MOVESET_KEY = "minecraft:trident";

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
        checks.put("companion override has the player's two-step one-handed combo", override != null && override.combat != null && override.combat.oneHandedSingle.size() == 2);
        checks.put("companion override has the player's two-step two-handed combo", override != null && override.combat != null && override.combat.twoHanded.size() == 2);
        checks.put("companion override has the player's mace combo",
                override != null && override.combat != null && override.combat.overrides.getOrDefault(MACE_MOVESET_KEY, List.of()).size() == 2);
        checks.put("companion override has the player's trident thrust",
                override != null && override.combat != null && override.combat.overrides.getOrDefault(TRIDENT_MOVESET_KEY, List.of()).size() == 1);
        checks.put("companion override has a jump attack entry",
                override != null && override.combat != null && override.combat.overrides.getOrDefault(HackersNSlashersCombatBridge.JUMP_ATTACK_MOVESET_KEY, List.of()).size() == 1);
        checks.put("companion one-handed steps carry the player's power attack",
                override != null && override.combat != null && !override.combat.oneHandedSingle.isEmpty() && override.combat.oneHandedSingle.get(0).onPowerAttack != null);
        for (String move : COMPANION_MOVES) {
            checks.put("companion move " + move + " loaded",
                    MoveDefinitionLoader.INSTANCE.hasMove(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/" + move)));
        }
        return checks;
    }
}
