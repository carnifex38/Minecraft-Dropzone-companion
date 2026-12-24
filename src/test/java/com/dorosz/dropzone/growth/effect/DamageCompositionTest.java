package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.social.RelationshipTier;

class DamageCompositionTest {
    private static final float RETREAT_FRACTION = 0.5F;
    private static final double CAP = 0.6D;
    private static final ActiveGrowth.TagMatcher NO_TAGS = tagId -> false;

    private static ActiveGrowth compile(RelationshipTier tier, int level, String... picks) {
        return ShippedGrowthData.compile(ShippedGrowthData.picks(picks), level, tier);
    }

    @Test
    void dealtBonusesAddInsteadOfCompounding() {
        ActiveGrowth active = compile(RelationshipTier.CLOSE, 25, "combat/0/fierce", "heart/1/brave_heart", "combat/4/giant_slayer");
        ConditionFacts facts = ShippedGrowthData.facts(1.0D, 60.0D, false, ShippedGrowthData.NEAR, false);
        double bonus = active.dealtBonus(facts, 0, new GrowthTimers(), 0L);
        assertEquals(0.45D, bonus, 1.0e-9D);
        assertEquals(1.45D, DamageComposition.dealtMultiplier(bonus), 1.0e-9D);
    }

    @Test
    void aBonusOnlyAppliesWhileItsConditionHolds() {
        ActiveGrowth bloodied = compile(RelationshipTier.STRANGER, 20, "combat/3/bloodied");
        GrowthTimers timers = new GrowthTimers();
        assertEquals(0.2D, bloodied.dealtBonus(ShippedGrowthData.facts(0.4D, 20.0D, false, 0.0D, false), 0, timers, 0L), 1.0e-9D);
        assertEquals(0.0D, bloodied.dealtBonus(ShippedGrowthData.facts(0.5D, 20.0D, false, 0.0D, false), 0, timers, 0L), 1.0e-9D);

        ActiveGrowth brave = compile(RelationshipTier.CLOSE, 1, "heart/1/brave_heart");
        assertEquals(0.1D, brave.dealtBonus(ShippedGrowthData.facts(1.0D, 20.0D, false, 100.0D, false), 0, timers, 0L), 1.0e-9D);
        assertEquals(0.0D, brave.dealtBonus(ShippedGrowthData.facts(1.0D, 20.0D, false, 101.0D, false), 0, timers, 0L), 1.0e-9D);
        assertEquals(0.0D, brave.dealtBonus(ShippedGrowthData.facts(1.0D, 20.0D, false, ConditionFacts.NO_OWNER_DISTANCE, false), 0, timers, 0L), 1.0e-9D);
    }

    @Test
    void openingStrikeNeedsAFirstHitAndGiantSlayerNeedsABigTarget() {
        GrowthTimers timers = new GrowthTimers();
        ActiveGrowth opening = compile(RelationshipTier.STRANGER, 10, "combat/1/opening_strike");
        assertEquals(0.25D, opening.dealtBonus(ShippedGrowthData.facts(1.0D, 20.0D, true, 0.0D, false), 0, timers, 0L), 1.0e-9D);
        assertEquals(0.0D, opening.dealtBonus(ShippedGrowthData.facts(1.0D, 20.0D, false, 0.0D, false), 0, timers, 0L), 1.0e-9D);
        ActiveGrowth giant = compile(RelationshipTier.STRANGER, 25, "combat/4/giant_slayer");
        assertEquals(0.25D, giant.dealtBonus(ShippedGrowthData.facts(1.0D, 40.0D, false, 0.0D, false), 0, timers, 0L), 1.0e-9D);
        assertEquals(0.0D, giant.dealtBonus(ShippedGrowthData.facts(1.0D, 39.9D, false, 0.0D, false), 0, timers, 0L), 1.0e-9D);
    }

    @Test
    void hordeBreakerCountsEnemiesUpToItsMaximum() {
        ActiveGrowth horde = compile(RelationshipTier.STRANGER, 25, "combat/4/horde_breaker");
        GrowthTimers timers = new GrowthTimers();
        ConditionFacts facts = ShippedGrowthData.calm();
        assertEquals(6.0D, horde.enemyScanRadius(), 1.0e-9D);
        assertEquals(0.0D, horde.dealtBonus(facts, 0, timers, 0L), 1.0e-9D);
        assertEquals(0.16D, horde.dealtBonus(facts, 2, timers, 0L), 1.0e-9D);
        assertEquals(0.24D, horde.dealtBonus(facts, 3, timers, 0L), 1.0e-9D);
        assertEquals(0.24D, horde.dealtBonus(facts, 12, timers, 0L), 1.0e-9D);
    }

    @Test
    void reductionsAddAndTheRulesCapStopsThem() {
        assertEquals(0.75D, DamageComposition.takenMultiplier(0.25D, CAP), 1.0e-9D);
        assertEquals(0.4D, DamageComposition.takenMultiplier(0.9D, CAP), 1.0e-9D);
        assertEquals(0.4D, DamageComposition.takenMultiplier(0.6D, CAP), 1.0e-9D);
        assertEquals(1.0D, DamageComposition.takenMultiplier(-0.5D, CAP), 1.0e-9D);
        assertEquals(1.0D, DamageComposition.takenMultiplier(0.5D, 0.0D), 1.0e-9D);
    }

    @Test
    void theRetreatHalvingComposesInEitherOrder() {
        double multiplier = DamageComposition.takenMultiplier(0.3D, CAP);
        float damage = 10.0F;
        float growthFirst = (float) (damage * multiplier) * RETREAT_FRACTION;
        float retreatFirst = (damage * RETREAT_FRACTION) * (float) multiplier;
        assertEquals(growthFirst, retreatFirst, 1.0e-6F);
        assertEquals(3.5F, growthFirst, 1.0e-6F);
    }

    @Test
    void theSummedDamageBonusStopsAtTheRulesCap() {
        assertEquals(0.4D, DamageComposition.cappedBonus(0.4D, 1.0D), 1.0e-9D);
        assertEquals(1.0D, DamageComposition.cappedBonus(1.55D, 1.0D), 1.0e-9D);
        assertEquals(0.0D, DamageComposition.cappedBonus(-0.2D, 1.0D), 1.0e-9D);
        assertEquals(1.0D, ShippedGrowthData.definitions().rules().maxDamageBonus(), 1.0e-9D);
    }

    @Test
    void takenReductionsFromSeveralPerksSumBeforeTheCap() {
        ActiveGrowth active = compile(RelationshipTier.BONDED, 25, "combat/3/bloodied", "heart/4/spouse");
        GrowthTimers timers = new GrowthTimers();
        ConditionFacts hurtAndNear = ShippedGrowthData.facts(0.3D, 0.0D, false, ShippedGrowthData.NEAR, false);
        assertEquals(0.25D, active.takenReduction(hurtAndNear, NO_TAGS, timers, 0L), 1.0e-9D);
        ConditionFacts healthyAndFar = ShippedGrowthData.facts(1.0D, 0.0D, false, ShippedGrowthData.FAR, false);
        assertEquals(0.0D, active.takenReduction(healthyAndFar, NO_TAGS, timers, 0L), 1.0e-9D);
    }

    @Test
    void ironhideOnlyCountsForTheTaggedDamage() {
        ActiveGrowth ironhide = compile(RelationshipTier.STRANGER, 15, "combat/2/ironhide");
        GrowthTimers timers = new GrowthTimers();
        ConditionFacts facts = ShippedGrowthData.calm();
        assertEquals(0.55D, ironhide.takenReduction(facts, tag -> tag.equals("dropzone:growth/hazard"), timers, 0L), 1.0e-9D);
        assertEquals(0.05D, ironhide.takenReduction(facts, NO_TAGS, timers, 0L), 1.0e-9D);
    }

    @Test
    void aWindowEffectOnlyCountsWhileItsWindowIsOpen() {
        ActiveGrowth guardian = compile(RelationshipTier.BONDED, 1, "heart/2/guardians_resolve");
        GrowthTimers timers = new GrowthTimers();
        timers.adaptTo(guardian);
        ConditionFacts facts = ShippedGrowthData.calm();
        assertEquals(0.0D, guardian.takenReduction(facts, NO_TAGS, timers, 100L), 1.0e-9D);
        timers.openWindow(0, guardian.windows()[0], 100L);
        assertEquals(0.25D, guardian.takenReduction(facts, NO_TAGS, timers, 100L), 1.0e-9D);
        assertEquals(0.25D, guardian.takenReduction(facts, NO_TAGS, timers, 259L), 1.0e-9D);
        assertEquals(0.0D, guardian.takenReduction(facts, NO_TAGS, timers, 260L), 1.0e-9D);
    }

    @Test
    void aSurvivedBlowLeavesTheConfiguredHealthAndAbsorptionIsCounted() {
        assertTrue(DamageComposition.isLethal(20.0F, 10.0F, 0.0F));
        assertTrue(DamageComposition.isLethal(10.0F, 10.0F, 0.0F));
        assertFalse(DamageComposition.isLethal(9.9F, 10.0F, 0.0F));
        assertFalse(DamageComposition.isLethal(12.0F, 10.0F, 4.0F));
        assertTrue(DamageComposition.isLethal(14.0F, 10.0F, 4.0F));
        assertEquals(6.0F, DamageComposition.damageLeavingHealth(10.0F, 0.0F, 4.0D), 1.0e-6F);
        assertEquals(10.0F, DamageComposition.damageLeavingHealth(10.0F, 4.0F, 4.0D), 1.0e-6F);
        assertEquals(0.0F, DamageComposition.damageLeavingHealth(3.0F, 0.0F, 4.0D), 1.0e-6F);
    }

    @Test
    void theMarkAndAuraBonusesStayOutsideThePerkSums() {
        ActiveGrowth none = ActiveGrowth.NONE;
        assertEquals(0.0D, none.dealtBonus(ShippedGrowthData.calm(), 0, new GrowthTimers(), 0L), 1.0e-9D);
        assertEquals(0.0D, none.takenReduction(ShippedGrowthData.calm(), NO_TAGS, new GrowthTimers(), 0L), 1.0e-9D);
    }
}
