package com.dorosz.dropzone.compat.hackersnslashers;

import java.util.LinkedHashMap;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.OptionalModIntegration;
import com.dorosz.dropzone.entity.CompanionWeapons;

import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.minecraft.resources.ResourceLocation;

public final class HackersNSlashersIntegration implements OptionalModIntegration {

    public static final ResourceLocation COMPANION_ENTITY_ID = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion");

    private final HackersNSlashersWeaponClassifier classifier = new HackersNSlashersWeaponClassifier();

    @Override
    public void activate() {
        this.classifier.probe();
        CompanionWeapons.addClassifier(this.classifier);
    }

    @Override
    public String summary() {
        return "companions treat every Hackers 'n Slashers melee weapon style as a melee weapon, compare them by attack damage, and stow the shield for two-handed styles";
    }

    @Override
    public Map<String, Boolean> selfChecks() {
        Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("weapon classifier still enabled", !this.classifier.isDisabled());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(COMPANION_ENTITY_ID);
        checks.put("companion mob_behavior_override loaded", override != null);
        checks.put("companion override keeps true sight", override != null && Boolean.TRUE.equals(override.perception.hasTrueSight));
        checks.put("companion override sees all around", override != null && Integer.valueOf(360).equals(override.perception.fieldOfView));
        checks.put("companion override opts out of threat retargeting", override != null && Boolean.FALSE.equals(override.perception.canSwitchTargets));
        return checks;
    }
}
