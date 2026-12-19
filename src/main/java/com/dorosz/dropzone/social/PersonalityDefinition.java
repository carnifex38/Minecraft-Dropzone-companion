package com.dorosz.dropzone.social;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record PersonalityDefinition(
        String displayName,
        String bio,
        Map<String, Map<String, List<String>>> dialoguePools,
        Map<String, String> giftAffinities,
        double chattiness,
        double callbackChance,
        double earnestness,
        double dangerSeeking,
        double sentimentality
) {
    public static final String ANY_TIER = "any";

    public static final Codec<PersonalityDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("display_name").forGetter(PersonalityDefinition::displayName),
            Codec.STRING.optionalFieldOf("bio", "").forGetter(PersonalityDefinition::bio),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()))
                    .optionalFieldOf("dialogue_pools", Map.of())
                    .forGetter(PersonalityDefinition::dialoguePools),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("gift_affinities", Map.of())
                    .forGetter(PersonalityDefinition::giftAffinities),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("chattiness", 1.0).forGetter(PersonalityDefinition::chattiness),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("callback_chance", 0.3).forGetter(PersonalityDefinition::callbackChance),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("earnestness", 0.5).forGetter(PersonalityDefinition::earnestness),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("danger_seeking", 0.5).forGetter(PersonalityDefinition::dangerSeeking),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("sentimentality", 0.5).forGetter(PersonalityDefinition::sentimentality)
    ).apply(instance, PersonalityDefinition::new));

    public List<String> linesFor(String triggerKey, RelationshipTier tier) {
        Map<String, List<String>> byTier = this.dialoguePools.get(triggerKey);
        if (byTier == null) {
            return List.of();
        }
        List<String> lines = byTier.get(tier.name().toLowerCase(Locale.ROOT));
        if (lines != null && !lines.isEmpty()) {
            return lines;
        }
        List<String> anyTier = byTier.get(ANY_TIER);
        return anyTier != null ? anyTier : List.of();
    }

    public GiftAffinity affinityFor(GiftCategory category) {
        String raw = this.giftAffinities.get(category.name().toLowerCase(Locale.ROOT));
        if (raw == null) {
            return GiftAffinity.NEUTRAL;
        }
        try {
            return GiftAffinity.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return GiftAffinity.NEUTRAL;
        }
    }
}
