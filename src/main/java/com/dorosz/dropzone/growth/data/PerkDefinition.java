package com.dorosz.dropzone.growth.data;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.growth.effect.EffectDisplay;
import com.dorosz.dropzone.growth.effect.GrowthEffect;

public record PerkDefinition(String id, String icon, Optional<String> requiresMod, List<GrowthEffect> effects) {
    public PerkDefinition {
        requiresMod = requiresMod.filter(mod -> !mod.isBlank());
        effects = List.copyOf(effects);
    }

    public List<String> displayValues() {
        return EffectDisplay.values(this.effects);
    }

    public List<String> effectTypes() {
        return this.effects.stream().map(GrowthEffect::typeName).toList();
    }
}
