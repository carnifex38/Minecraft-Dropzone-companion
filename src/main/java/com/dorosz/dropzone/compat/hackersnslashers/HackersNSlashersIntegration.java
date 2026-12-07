package com.dorosz.dropzone.compat.hackersnslashers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionWeapons;

import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.dndats.hackersandslashers.datapacks.models.MovesetActionData;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.minecraft.resources.ResourceLocation;

public final class HackersNSlashersIntegration implements OptionalModIntegration {

    public static final ResourceLocation COMPANION_ENTITY_ID = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion");
    public static final String HNS_NAMESPACE = "hackersandslashers";
    public static final String POWER_MOVE_PATH_PREFIX = "companion/power_";
    public static final List<String> COMPANION_MOVES = List.of(
            "sword_leftswing", "sword_rightswing", "power_sword_thrust",
            "greatsword_leftswing", "greatsword_rightswing",
            "smash_rightswing", "smash_leftswing", "power_smash_thrust",
            "trident_thrust", "power_trident_thrust",
            "jump_slam", "power_slam",
            "dagger_leftswing", "dagger_rightswing", "power_dagger_swing",
            "katana_rightswing", "katana_leftswing", "katana_rightswing2", "katana_leftswing2", "power_katana_slash",
            "power_rapier_thrust",
            "staff_leftswing", "staff_rightswing",
            "glaive_leftswing", "glaive_rightswing", "glaive_leftswing2",
            "power_scythe_spin", "power_battleaxe_spin", "power_chakram_throw");

    private final HackersNSlashersWeaponClassifier classifier = new HackersNSlashersWeaponClassifier();
    private final HackersNSlashersCombatBridge combatBridge = new HackersNSlashersCombatBridge();

    @Override
    public void activate() {
        this.classifier.probe();
        this.combatBridge.probe();
        CompanionWeapons.addClassifier(this.classifier);
        CompanionCombat.install(this.combatBridge);
        HackersNSlashersSleepGuard.install();
    }

    @Override
    public String summary() {
        return "companions treat every Hackers 'n Slashers melee weapon style as a melee weapon, compare them by attack damage, stow the shield for two-handed styles, "
                + "parry into a stagger and riposte, swing with its animated combos while enable_experimental_mob_combat is on, "
                + "and stay asleep when its stealth system tries to wake them";
    }

    public static List<WeaponStyle> meleeStylesWithAnAttackCombo() {
        List<WeaponStyle> styles = new ArrayList<>();
        for (WeaponStyle style : WeaponStyle.values()) {
            if (style == WeaponStyle.UNKNOWN) {
                continue;
            }
            WeaponStatOverride preset = WeaponStatOverrideLoader.INSTANCE.getOverride(ResourceLocation.fromNamespaceAndPath(HNS_NAMESPACE, style.getPresetJsonName()));
            if (preset == null || preset.moveset == null) {
                continue;
            }
            MovesetActionData attacks = preset.moveset.actions.get(HackersNSlashersCombatBridge.ATTACK_EVENT);
            if (attacks != null && !attacks.oneHanded.isEmpty()) {
                styles.add(style);
            }
        }
        return styles;
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("weapon classifier still enabled", !this.classifier.isDisabled());
        checks.put("combat bridge still enabled", !this.combatBridge.isDisabled());
        checks.put("sleep guard listening to entity ticks", HackersNSlashersSleepGuard.isInstalled());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(COMPANION_ENTITY_ID);
        checks.put("companion mob_behavior_override loaded", override != null);
        checks.put("companion override keeps true sight", override != null && Boolean.TRUE.equals(override.perception.hasTrueSight));
        checks.put("companion override sees all around", override != null && Integer.valueOf(360).equals(override.perception.fieldOfView));
        checks.put("companion override opts out of threat retargeting", override != null && Boolean.FALSE.equals(override.perception.canSwitchTargets));
        checks.put("companion override has the player's two-step one-handed combo", override != null && override.combat != null && override.combat.oneHandedSingle.size() == 2);
        checks.put("companion override has the player's two-step two-handed combo", override != null && override.combat != null && override.combat.twoHanded.size() == 2);
        checks.put("companion override has a jump attack entry",
                override != null && override.combat != null && override.combat.overrides.getOrDefault(HackersNSlashersCombatBridge.JUMP_ATTACK_MOVESET_KEY, List.of()).size() == 1);
        checks.put("companion one-handed steps carry the player's power attack",
                override != null && override.combat != null && !override.combat.oneHandedSingle.isEmpty() && override.combat.oneHandedSingle.get(0).onPowerAttack != null);
        for (WeaponStyle style : meleeStylesWithAnAttackCombo()) {
            String key = HackersNSlashersCombatBridge.styleMovesetKey(style);
            checks.put("companion override has a combo for the " + style.getPresetJsonName() + " style",
                    override != null && override.combat != null && !override.combat.overrides.getOrDefault(key, List.of()).isEmpty());
        }
        for (String move : COMPANION_MOVES) {
            checks.put("companion move " + move + " loaded",
                    MoveDefinitionLoader.INSTANCE.hasMove(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion/" + move)));
        }
        return checks;
    }
}
