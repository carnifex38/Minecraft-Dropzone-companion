package com.dorosz.dropzone.social;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record PersonalityDefinition(String displayName, Map<String, Map<String, List<String>>> dialoguePools) {
    public static final Codec<PersonalityDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("display_name").forGetter(PersonalityDefinition::displayName),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()))
                    .optionalFieldOf("dialogue_pools", Map.of())
                    .forGetter(PersonalityDefinition::dialoguePools)
    ).apply(instance, PersonalityDefinition::new));

    public List<String> linesFor(String triggerKey, RelationshipTier tier) {
        Map<String, List<String>> byTier = this.dialoguePools.get(triggerKey);
        if (byTier == null) {
            return List.of();
        }
        List<String> lines = byTier.get(tier.name().toLowerCase(Locale.ROOT));
        return lines != null ? lines : List.of();
    }
}
