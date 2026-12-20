package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthJson;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.google.gson.JsonParser;

class EffectJsonTest {
    private static Optional<PerkDefinition> parse(String effects, List<String> problems) {
        String text = "{\"format\": 1, \"effects\": [" + effects + "]}";
        return GrowthJson.parsePerk("dropzone:test", JsonParser.parseString(text), problems);
    }

    private static List<String> problemsFor(String effects) {
        List<String> problems = new ArrayList<>();
        assertTrue(parse(effects, problems).isEmpty(), effects);
        return problems;
    }

    private static boolean mentions(List<String> problems, String text) {
        return problems.stream().anyMatch(problem -> problem.contains(text));
    }

    private static GrowthEffect single(String effect) {
        List<String> problems = new ArrayList<>();
        PerkDefinition perk = parse(effect, problems).orElseThrow();
        assertEquals(List.of(), problems);
        return perk.effects().get(0);
    }

    @Test
    void everyShippedPerkParsesIntoTypedEffects() {
        GrowthDefinitions definitions = ShippedGrowthData.definitions();
        assertEquals(32, definitions.perks().size());
        for (PerkDefinition perk : definitions.perks().values()) {
            assertTrue(!perk.effects().isEmpty(), perk.id());
        }
    }

    @Test
    void momentumKeepsEveryStreakParameter() {
        PerkDefinition momentum = ShippedGrowthData.definitions().perk("dropzone:momentum").orElseThrow();
        assertEquals(new GrowthEffect.Streak(0.15D, 3, 120, 100), momentum.effects().get(0));
    }

    @Test
    void ascendantCarriesALevelScaleOnBothOfItsEffects() {
        PerkDefinition ascendant = ShippedGrowthData.definitions().perk("dropzone:ascendant").orElseThrow();
        GrowthEffect.DamageDealt dealt = (GrowthEffect.DamageDealt) ascendant.effects().get(0);
        GrowthEffect.Attribute attribute = (GrowthEffect.Attribute) ascendant.effects().get(1);
        assertEquals(Optional.of(new LevelScale(25, 50)), dealt.levelScale());
        assertEquals(Optional.of(new LevelScale(25, 50)), attribute.levelScale());
        assertEquals(AttributeOperation.ADD_MULTIPLIED_BASE, attribute.operation());
    }

    @Test
    void rallyHoldsItsNestedEffectsInsideTheWindow() {
        PerkDefinition rally = ShippedGrowthData.definitions().perk("dropzone:rally").orElseThrow();
        GrowthEffect.OwnerHurtWindow window = (GrowthEffect.OwnerHurtWindow) rally.effects().get(0);
        assertEquals(0.5D, window.ownerBelow());
        assertEquals(160, window.durationTicks());
        assertEquals(1200, window.cooldownTicks());
        assertEquals(List.of("attribute", "damage_dealt"), window.effects().stream().map(GrowthEffect::typeName).toList());
    }

    @Test
    void ironhideNamesItsDamageTagAndConditionsParse() {
        GrowthEffect.DamageTaken ironhide = (GrowthEffect.DamageTaken) ShippedGrowthData.definitions()
                .perk("dropzone:ironhide").orElseThrow().effects().get(0);
        assertEquals(Optional.of("dropzone:growth/hazard"), ironhide.damageTag());
        GrowthEffect.DamageTaken spouse = (GrowthEffect.DamageTaken) ShippedGrowthData.definitions()
                .perk("dropzone:spouse").orElseThrow().effects().get(0);
        assertEquals(10.0D, spouse.when().nearOwnerRadius());
        GrowthEffect.DamageDealt bloodied = (GrowthEffect.DamageDealt) ShippedGrowthData.definitions()
                .perk("dropzone:bloodied").orElseThrow().effects().get(0);
        assertEquals(0.5D, bloodied.when().selfHealthBelow());
    }

    @Test
    void anArrowEffectDefaultsTheParameterItOmits() {
        GrowthEffect.Arrow speed = (GrowthEffect.Arrow) single("{\"type\": \"dropzone:arrow\", \"speed_multiplier\": 1.3}");
        assertEquals(new GrowthEffect.Arrow(1.3D, 0), speed);
        GrowthEffect.Arrow pierce = (GrowthEffect.Arrow) single("{\"type\": \"dropzone:arrow\", \"pierce_level\": 1}");
        assertEquals(new GrowthEffect.Arrow(1.0D, 1), pierce);
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:arrow\"}"), "speed_multiplier or a pierce_level"));
    }

    @Test
    void aMissingOrOutOfRangeParameterIsNamed() {
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_dealt\"}"), "\"bonus\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_taken\", \"reduction\": 1.5}"), "\"reduction\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:streak\", \"bonus\": 0.1, \"hits\": 0, \"window_ticks\": 1, \"duration_ticks\": 1}"), "\"hits\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:survive_lethal\", \"leave_health\": 4}"), "\"cooldown_ticks\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:bow_interval\"}"), "\"min_attack_interval\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:mastery\", \"factor\": 0.5}"), "\"factor\""));
    }

    @Test
    void anEffectThatWouldHurtTheCompanionIsRejected() {
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_dealt\", \"bonus\": -0.1}"), "\"bonus\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:heal_on_hit\", \"fraction\": -0.1}"), "\"fraction\""));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:dialogue_weight\", \"weights\": {\"banter\": -1}}"), "banter"));
    }

    @Test
    void aConditionIsOnlyAcceptedWhereTheEffectCanUseIt() {
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:streak\", \"bonus\": 0.1, \"hits\": 3, \"window_ticks\": 1,"
                + " \"duration_ticks\": 1, \"when\": {\"near_owner\": 10}}"), "does not support"));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_taken\", \"reduction\": 0.1,"
                + " \"when\": {\"first_hit_on_target\": true}}"), "does not support"));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:attribute\", \"attribute\": \"minecraft:generic.armor\","
                + " \"operation\": \"add_value\", \"amount\": 1, \"when\": {\"self_health_below\": 0.5}}"), "does not support"));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_dealt\", \"bonus\": 0.1, \"when\": {\"near_owner\": 0}}"), "near_owner"));
    }

    @Test
    void aWindowCanOnlyHoldAttributeAndDamageEffects() {
        List<String> problems = problemsFor("{\"type\": \"dropzone:owner_hurt_window\", \"owner_below\": 0.5, \"duration_ticks\": 10,"
                + " \"cooldown_ticks\": 10, \"effects\": [{\"type\": \"dropzone:regen\", \"hearts\": 1, \"interval_ticks\": 10}]}");
        assertTrue(mentions(problems, "cannot hold"));
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:owner_hurt_window\", \"owner_below\": 0.5, \"duration_ticks\": 10,"
                + " \"cooldown_ticks\": 10, \"effects\": []}"), "at least one nested effect"));
    }

    @Test
    void aLevelScaleNeedsACapAboveItsStart() {
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_dealt\", \"bonus\": 0.01,"
                + " \"level_scale\": {\"after\": 25, \"cap\": 25}}"), "cap"));
    }

    @Test
    void aPerEnemyCountNeedsARadiusAndAMaximum() {
        GrowthEffect.DamageDealt dealt = (GrowthEffect.DamageDealt) single("{\"type\": \"dropzone:damage_dealt\", \"bonus\": 0.1,"
                + " \"per_enemy_within\": {\"radius\": 6, \"max\": 3}}");
        assertEquals(Optional.of(new GrowthEffect.PerEnemy(6.0D, 3)), dealt.perEnemyWithin());
        assertTrue(mentions(problemsFor("{\"type\": \"dropzone:damage_dealt\", \"bonus\": 0.1, \"per_enemy_within\": {\"radius\": 6}}"), "\"max\""));
    }

    @Test
    void strengthScalingTouchesOnlyTheStrengthNumbers() {
        GrowthEffect.Streak streak = (GrowthEffect.Streak) new GrowthEffect.Streak(0.15D, 3, 120, 100).withStrength(1.25D);
        assertEquals(0.1875D, streak.bonus(), 1.0e-9D);
        assertEquals(3, streak.hits());
        assertEquals(120, streak.windowTicks());
        assertEquals(100, streak.durationTicks());
        assertEquals(new GrowthEffect.SurviveLethal(4.0D, 6000), new GrowthEffect.SurviveLethal(4.0D, 6000).withStrength(1.25D));
        GrowthEffect.Arrow arrow = (GrowthEffect.Arrow) new GrowthEffect.Arrow(1.3D, 1).withStrength(1.25D);
        assertEquals(1.375D, arrow.speedMultiplier(), 1.0e-9D);
        assertEquals(1, arrow.pierceLevel());
        GrowthEffect.DamageTaken taken = (GrowthEffect.DamageTaken) new GrowthEffect.DamageTaken(0.9D, EffectConditions.NONE, Optional.empty()).withStrength(1.25D);
        assertEquals(1.0D, taken.reduction(), 1.0e-9D);
        assertEquals(new GrowthEffect.BowInterval(12), new GrowthEffect.BowInterval(12).withStrength(1.25D));
    }
}
