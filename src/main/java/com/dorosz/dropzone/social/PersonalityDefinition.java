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
        double callbackChance
) {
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
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("callback_chance", 0.3).forGetter(PersonalityDefinition::callbackChance)
    ).apply(instance, PersonalityDefinition::new));

    public List<String> linesFor(String triggerKey, RelationshipTier tier) {
        Map<String, List<String>> byTier = this.dialoguePools.get(triggerKey);
        if (byTier == null) {
            return List.of();
        }
        List<String> lines = byTier.get(tier.name().toLowerCase(Locale.ROOT));
        return lines != null ? lines : List.of();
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
