package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.sparring.SparringTalents;
import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRules;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.social.RelationshipTier;

class ActiveGrowthCompilerTest {
    private static final GrowthTimers TIMERS = new GrowthTimers();

    private static double dealt(ActiveGrowth active, ConditionFacts facts) {
        return active.dealtBonus(facts, 0, TIMERS, 0L);
    }

    @Test
    void aSparringRuleLeavesOutTheTracksItSwitchesOff() {
        GrowthDefinitions definitions = ShippedGrowthData.definitions();
        ActiveGrowthCompiler.Inputs inputs = new ActiveGrowthCompiler.Inputs(
                definitions, definitions.defaultTree(), ShippedGrowthData.picks("combat/0/fierce", "heart/1/brave_heart"),
                50, RelationshipTier.BONDED, id -> true);
        assertEquals(0.2D, dealt(ActiveGrowthCompiler.compile(inputs), ShippedGrowthData.calm()), 1.0e-9D);
        assertEquals(0.2D, dealt(ActiveGrowthCompiler.compile(inputs, SparringTalents.ALL::allows), ShippedGrowthData.calm()), 1.0e-9D);
        assertEquals(0.1D, dealt(ActiveGrowthCompiler.compile(inputs, SparringTalents.COMBAT_ONLY::allows), ShippedGrowthData.calm()), 1.0e-9D);
        assertSame(ActiveGrowth.NONE, ActiveGrowthCompiler.compile(inputs, SparringTalents.OFF::allows));
    }

    @Test
    void noPicksCompileToTheSharedEmptyInstance() {
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(new CompanionGrowth(), 50, RelationshipTier.BONDED));
    }

    @Test
    void aSingleDamagePerkBecomesOneAdditiveTerm() {
        ActiveGrowth active = ShippedGrowthData.compile(ShippedGrowthData.picks("combat/0/fierce"), 5, RelationshipTier.STRANGER);
        assertEquals(1, active.dealtTerms().length);
        assertEquals(0.1D, dealt(active, ShippedGrowthData.calm()), 1.0e-9D);
    }

    @Test
    void theMasterSwitchOffCompilesEverythingAway() {
        GrowthDefinitions enabled = ShippedGrowthData.definitions();
        GrowthDefinitions disabled = new GrowthDefinitions(
                new GrowthRules(false, 50, 0.5D, 32, 0.6D), enabled.perks(), enabled.trees(), enabled.unavailablePerks(), 1L);
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(disabled, ShippedGrowthData.picks("combat/0/fierce"), 50, RelationshipTier.BONDED));
    }

    @Test
    void aCombatPickBelowItsLevelIsInert() {
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(ShippedGrowthData.picks("combat/0/fierce"), 4, RelationshipTier.BONDED));
    }

    @Test
    void aHeartPickFollowsTheBondTierAndComesBackWithIt() {
        CompanionGrowth growth = ShippedGrowthData.picks("heart/1/brave_heart");
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(growth, 1, RelationshipTier.FRIEND));
        assertEquals(1, ShippedGrowthData.compile(growth, 1, RelationshipTier.CLOSE).dealtTerms().length);
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(growth, 1, RelationshipTier.ACQUAINTANCE));
    }

    @Test
    void aPerkWithAMissingModIsInertButItsPickIsKept() {
        GrowthDefinitions withoutIrons = ShippedGrowthData.definitions(Set.of());
        CompanionGrowth growth = ShippedGrowthData.picks("combat/1/deep_well");
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(withoutIrons, growth, 10, RelationshipTier.STRANGER));
        assertEquals(Optional.of("dropzone:deep_well"), growth.pickAt("combat", 1));
        assertEquals(1, ShippedGrowthData.compile(ShippedGrowthData.definitions(), growth, 10, RelationshipTier.STRANGER).attributeTerms().length);
    }

    @Test
    void aPickThatIsNoLongerAnOptionOfItsTierIsInert() {
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(ShippedGrowthData.picks("combat/0/momentum"), 50, RelationshipTier.BONDED));
    }

    @Test
    void anUnknownAttributeIsDroppedWhileTheRestOfThePerkStays() {
        GrowthDefinitions definitions = ShippedGrowthData.definitions();
        CompanionGrowth growth = ShippedGrowthData.picks("combat/4/ascendant");
        ActiveGrowth active = ActiveGrowthCompiler.compile(new ActiveGrowthCompiler.Inputs(
                definitions, definitions.defaultTree(), growth, 30, RelationshipTier.STRANGER, id -> false));
        assertEquals(0, active.attributeTerms().length);
        assertEquals(1, active.dealtTerms().length);
    }

    @Test
    void ascendantGrowsOneStepPerLevelPastTwentyFiveAndStopsAtFifty() {
        CompanionGrowth growth = ShippedGrowthData.picks("combat/4/ascendant");
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(growth, 25, RelationshipTier.STRANGER));
        ActiveGrowth level30 = ShippedGrowthData.compile(growth, 30, RelationshipTier.STRANGER);
        assertEquals(0.03D, level30.dealtTerms()[0].bonus(), 1.0e-9D);
        assertEquals(0.03D, level30.attributeTerms()[0].amount(), 1.0e-9D);
        assertEquals(0.15D, ShippedGrowthData.compile(growth, 50, RelationshipTier.STRANGER).dealtTerms()[0].bonus(), 1.0e-9D);
        assertEquals(0.15D, ShippedGrowthData.compile(growth, 80, RelationshipTier.STRANGER).dealtTerms()[0].bonus(), 1.0e-9D);
    }

    @Test
    void masteryScalesTiersOneToFourAndNothingAbove() {
        CompanionGrowth growth = ShippedGrowthData.picks("combat/0/fierce", "combat/3/siphon", "combat/4/mastery");
        ActiveGrowth active = ShippedGrowthData.compile(growth, 25, RelationshipTier.STRANGER);
        assertEquals(0.125D, active.dealtTerms()[0].bonus(), 1.0e-9D);
        assertEquals(0.0625D, active.healOnHitFraction(), 1.0e-9D);
    }

    @Test
    void masteryLeavesDurationsAndThresholdsAlone() {
        CompanionGrowth growth = ShippedGrowthData.picks("combat/2/momentum", "combat/4/mastery");
        ActiveGrowth active = ShippedGrowthData.compile(growth, 25, RelationshipTier.STRANGER);
        assertEquals(0.1875D, active.streak().bonus(), 1.0e-9D);
        assertEquals(3, active.streak().hits());
        assertEquals(120, active.streak().windowTicks());
        assertEquals(100, active.streak().durationTicks());
    }

    @Test
    void masteryReachesIntoAWindowsNestedEffects() {
        CompanionGrowth growth = ShippedGrowthData.picks("heart/2/rally", "combat/4/mastery");
        ActiveGrowth active = ShippedGrowthData.compile(growth, 25, RelationshipTier.BONDED);
        assertEquals(1, active.windows().length);
        assertEquals(0.1875D, active.dealtTerms()[0].bonus(), 1.0e-9D);
        assertEquals(0.375D, active.attributeTerms()[0].amount(), 1.0e-9D);
        assertEquals(0, active.dealtTerms()[0].windowSlot());
        assertEquals(160, active.windows()[0].durationTicks());
    }

    @Test
    void theArrowPerksMergeIntoOneSpeedAndOnePierceLevel() {
        CompanionGrowth growth = ShippedGrowthData.picks("combat/1/swift_arrows", "combat/3/piercing_arrows");
        ActiveGrowth active = ShippedGrowthData.compile(growth, 20, RelationshipTier.STRANGER);
        assertEquals(1.3D, active.arrowSpeedMultiplier(), 1.0e-9D);
        assertEquals(1, active.arrowPierceLevel());
        assertEquals(15, ShippedGrowthData.compile(ShippedGrowthData.picks("combat/1/quick_draw"), 10, RelationshipTier.STRANGER).bowIntervalOr(20));
        assertEquals(20, ActiveGrowth.NONE.bowIntervalOr(20));
    }

    @Test
    void eagerRaisesAttackSpeedByATenthOfTheTotalOnlyNearTheOwner() {
        ActiveGrowth active = ShippedGrowthData.compile(ShippedGrowthData.picks("heart/0/eager"), 1, RelationshipTier.FRIEND);
        assertEquals(1, active.attributeTerms().length);
        ActiveGrowth.AttributeTerm term = active.attributeTerms()[0];
        assertEquals("minecraft:generic.attack_speed", term.attributeId());
        assertEquals(AttributeOperation.ADD_MULTIPLIED_TOTAL, term.operation());
        assertEquals(0.1D, term.amount(), 1.0e-9D);
        assertEquals(10.0D, term.nearOwnerRadius(), 1.0e-9D);
        assertSame(ActiveGrowth.NONE, ShippedGrowthData.compile(ShippedGrowthData.picks("heart/0/eager"), 1, RelationshipTier.ACQUAINTANCE));
    }

    @Test
    void dialogueWeightsDefaultToOneAndRaiseTheNamedTopics() {
        GrowthDefinitions shipped = ShippedGrowthData.definitions();
        PerkDefinition chatty = new PerkDefinition("test:chatty", "minecraft:honey_bottle", Optional.empty(),
                List.of(new GrowthEffect.DialogueWeight(Map.of(DialogueWeights.BANTER, 1.5D, DialogueWeights.RETELLING, 1.5D))));
        TreeDefinition tree = new TreeDefinition(GrowthDefinitions.DEFAULT_TREE_ID, List.of(
                new TreeDefinition.Track("heart", GrowthMeter.BOND, List.of(
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atTier(RelationshipTier.FRIEND), false, List.of(
                                new TreeDefinition.Slot(GrowthLane.ALL, Optional.empty(), List.of(
                                        new TreeDefinition.Option("test:chatty", Optional.empty()),
                                        new TreeDefinition.Option("dropzone:sturdy_bond", Optional.empty())))))))));
        Map<String, PerkDefinition> perks = new HashMap<>(shipped.perks());
        perks.put(chatty.id(), chatty);
        GrowthDefinitions definitions = new GrowthDefinitions(shipped.rules(), perks, Map.of(GrowthDefinitions.DEFAULT_TREE_ID, tree), shipped.unavailablePerks(), 1L);
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 0, "test:chatty");
        ActiveGrowth active = ShippedGrowthData.compile(definitions, growth, 1, RelationshipTier.FRIEND);
        assertEquals(1.5D, active.dialogueWeight(DialogueWeights.BANTER), 1.0e-9D);
        assertEquals(1.5D, active.dialogueWeight(DialogueWeights.RETELLING), 1.0e-9D);
        assertEquals(1.0D, active.dialogueWeight("anything_else"), 1.0e-9D);
        assertEquals(1.0D, ActiveGrowth.NONE.dialogueWeight(DialogueWeights.BANTER), 1.0e-9D);
    }

    @Test
    void eachTimedEffectLandsInItsOwnSlot() {
        ActiveGrowth endurance = ShippedGrowthData.compile(ShippedGrowthData.picks("heart/3/endurance"), 1, RelationshipTier.BONDED);
        assertEquals(new ActiveGrowth.SurviveSpec(4.0D, 6000), endurance.surviveLethal());
        ActiveGrowth valor = ShippedGrowthData.compile(ShippedGrowthData.picks("heart/3/valor"), 1, RelationshipTier.BONDED);
        assertEquals(new ActiveGrowth.StackSpec(0.15D, 3, 100), valor.stacks());
        ActiveGrowth sunder = ShippedGrowthData.compile(ShippedGrowthData.picks("combat/4/sunder"), 25, RelationshipTier.STRANGER);
        assertEquals(new ActiveGrowth.MarkSpec(0.1D, 100), sunder.mark());
        ActiveGrowth warding = ShippedGrowthData.compile(ShippedGrowthData.picks("combat/4/warding_presence"), 25, RelationshipTier.STRANGER);
        assertEquals(new ActiveGrowth.AuraSpec(0.1D, 8.0D), warding.aura());
        ActiveGrowth comfort = ShippedGrowthData.compile(ShippedGrowthData.picks("heart/1/comfort"), 1, RelationshipTier.CLOSE);
        assertEquals(2.0D, comfort.regen().healthPerInterval(), 1.0e-9D);
        assertEquals(400, comfort.regen().intervalTicks());
        assertTrue(comfort.needsPeriodicTick());
    }

    @Test
    void anInertCompileReportsNoTickWork() {
        assertTrue(ActiveGrowth.NONE.isInert());
        assertEquals(false, ActiveGrowth.NONE.needsPeriodicTick());
        assertEquals(0.0D, ActiveGrowth.NONE.enemyScanRadius());
    }
}
