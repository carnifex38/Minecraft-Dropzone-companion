package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.state.GrowthPicks.Request;
import com.dorosz.dropzone.growth.state.GrowthPicks.Result;
import com.dorosz.dropzone.growth.state.GrowthPicks.Standing;
import com.dorosz.dropzone.social.RelationshipTier;

class GrowthPicksTest {
    private static final TreeDefinition TREE = TestTrees.smallTree();
    private static final Predicate<String> EVERY_PERK = perkId -> true;
    private static final Set<GrowthLane> MELEE_ONLY = EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE);

    private static Standing standing(int level, RelationshipTier tier, Set<GrowthLane> lanes) {
        return new Standing(level, tier, lanes);
    }

    private static Result check(Standing standing, CompanionGrowth growth, Request request) {
        return GrowthPicks.check(true, TREE, standing, growth, EVERY_PERK, request);
    }

    @Test
    void anUnlockedTierAcceptsAPick() {
        CompanionGrowth growth = new CompanionGrowth();
        Result result = GrowthPicks.pick(true, TREE, standing(5, RelationshipTier.STRANGER, MELEE_ONLY), growth, EVERY_PERK,
                new Request("combat", 0, 0, 1));
        assertEquals(Result.OK, result);
        assertEquals(Optional.of("test:fierce"), growth.pickAt("combat", 0));
    }

    @Test
    void aRefusedPickWritesNothing() {
        CompanionGrowth growth = new CompanionGrowth();
        Result result = GrowthPicks.pick(true, TREE, standing(4, RelationshipTier.STRANGER, MELEE_ONLY), growth, EVERY_PERK,
                new Request("combat", 0, 0, 0));
        assertEquals(Result.TIER_LOCKED, result);
        assertEquals(0, growth.pickCount());
    }

    @Test
    void theMasterSwitchBlocksEverything() {
        CompanionGrowth growth = new CompanionGrowth();
        Result result = GrowthPicks.check(false, TREE, standing(50, RelationshipTier.BONDED, MELEE_ONLY), growth, EVERY_PERK,
                new Request("combat", 0, 0, 0));
        assertEquals(Result.GROWTH_DISABLED, result);
    }

    @Test
    void requestsOutsideTheTreeAreNamedPrecisely() {
        Standing standing = standing(50, RelationshipTier.BONDED, MELEE_ONLY);
        CompanionGrowth growth = new CompanionGrowth();
        assertEquals(Result.UNKNOWN_TRACK, check(standing, growth, new Request("hands", 0, 0, 0)));
        assertEquals(Result.UNKNOWN_TIER, check(standing, growth, new Request("combat", 9, 0, 0)));
        assertEquals(Result.UNKNOWN_TIER, check(standing, growth, new Request("combat", -1, 0, 0)));
        assertEquals(Result.UNKNOWN_SLOT, check(standing, growth, new Request("combat", 0, 3, 0)));
        assertEquals(Result.UNKNOWN_OPTION, check(standing, growth, new Request("combat", 0, 0, 2)));
        assertEquals(Result.UNKNOWN_OPTION, check(standing, growth, new Request("combat", 0, 0, -1)));
    }

    @Test
    void aTierTakesOnePickOnly() {
        CompanionGrowth growth = new CompanionGrowth();
        Standing standing = standing(10, RelationshipTier.STRANGER, MELEE_ONLY);
        assertEquals(Result.OK, GrowthPicks.pick(true, TREE, standing, growth, EVERY_PERK, new Request("combat", 0, 0, 0)));
        assertEquals(Result.ALREADY_PICKED, check(standing, growth, new Request("combat", 0, 0, 1)));
    }

    @Test
    void theTierBeforeMustBePickedFirst() {
        CompanionGrowth growth = new CompanionGrowth();
        Standing standing = standing(10, RelationshipTier.STRANGER, MELEE_ONLY);
        assertEquals(Result.PREVIOUS_TIER_UNPICKED, check(standing, growth, new Request("combat", 1, 0, 0)));
        growth.recordPick("combat", 0, "test:tough");
        assertEquals(Result.OK, check(standing, growth, new Request("combat", 1, 0, 0)));
    }

    @Test
    void aLaneTheCompanionDoesNotFightInIsRefused() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "test:tough");
        Standing standing = standing(10, RelationshipTier.STRANGER, MELEE_ONLY);
        assertEquals(Result.LANE_INACTIVE, check(standing, growth, new Request("combat", 1, 1, 0)));
        assertEquals(Result.OK, check(standing, growth, new Request("combat", 1, 0, 0)));
    }

    @Test
    void choosingInOneLaneLocksTheOthersAtThatTier() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "test:tough");
        Standing hybrid = standing(10, RelationshipTier.STRANGER, EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE, GrowthLane.RANGED));
        assertEquals(Result.OK, GrowthPicks.pick(true, TREE, hybrid, growth, EVERY_PERK, new Request("combat", 1, 1, 0)));
        assertEquals(Result.ALREADY_PICKED, check(hybrid, growth, new Request("combat", 1, 0, 0)));
    }

    @Test
    void heartTiersFollowTheRelationshipTier() {
        CompanionGrowth growth = new CompanionGrowth();
        Standing acquaintance = standing(50, RelationshipTier.ACQUAINTANCE, MELEE_ONLY);
        Standing friend = standing(0, RelationshipTier.FRIEND, MELEE_ONLY);
        assertEquals(Result.TIER_LOCKED, check(acquaintance, growth, new Request("heart", 0, 0, 0)));
        assertEquals(Result.OK, check(friend, growth, new Request("heart", 0, 0, 0)));
    }

    @Test
    void theSecretTierWaitsForTheTierBeforeIt() {
        CompanionGrowth growth = new CompanionGrowth();
        Standing bonded = standing(0, RelationshipTier.BONDED, MELEE_ONLY);
        assertEquals(Result.PREVIOUS_TIER_UNPICKED, check(bonded, growth, new Request("heart", 1, 0, 0)));
        growth.recordPick("heart", 0, "test:cheerful");
        assertEquals(Result.OK, check(bonded, growth, new Request("heart", 1, 0, 1)));
    }

    @Test
    void aPerkThatCannotBeUsedIsRefused() {
        CompanionGrowth growth = new CompanionGrowth();
        Standing standing = standing(5, RelationshipTier.STRANGER, MELEE_ONLY);
        Predicate<String> noFierce = perkId -> !perkId.equals("test:fierce");
        assertEquals(Result.PERK_UNAVAILABLE,
                GrowthPicks.check(true, TREE, standing, growth, noFierce, new Request("combat", 0, 0, 1)));
        assertEquals(Result.OK,
                GrowthPicks.check(true, TREE, standing, growth, noFierce, new Request("combat", 0, 0, 0)));
    }
}
