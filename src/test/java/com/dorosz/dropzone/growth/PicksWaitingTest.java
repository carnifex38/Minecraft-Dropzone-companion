package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.PicksWaiting;
import com.dorosz.dropzone.social.RelationshipTier;

class PicksWaitingTest {
    private static final TreeDefinition TREE = TestTrees.smallTree();

    @Test
    void nothingWaitsBeforeAnyTierIsReached() {
        assertEquals(0, PicksWaiting.count(TREE, new CompanionGrowth(), 4, RelationshipTier.ACQUAINTANCE));
    }

    @Test
    void eachReachedCombatTierWaitsUntilItIsPicked() {
        CompanionGrowth growth = new CompanionGrowth();
        assertEquals(1, PicksWaiting.count(TREE, growth, 5, RelationshipTier.STRANGER));
        assertEquals(2, PicksWaiting.count(TREE, growth, 10, RelationshipTier.STRANGER));
        growth.recordPick("combat", 0, "test:tough");
        assertEquals(1, PicksWaiting.count(TREE, growth, 10, RelationshipTier.STRANGER));
    }

    @Test
    void aHeartTierWaitsOnceTheBondReachesIt() {
        CompanionGrowth growth = new CompanionGrowth();
        assertEquals(0, PicksWaiting.count(TREE, growth, 0, RelationshipTier.ACQUAINTANCE));
        assertEquals(1, PicksWaiting.count(TREE, growth, 0, RelationshipTier.FRIEND));
        growth.recordPick("heart", 0, "test:cheerful");
        assertEquals(0, PicksWaiting.count(TREE, growth, 0, RelationshipTier.FRIEND));
    }

    @Test
    void aSecretTierNeverCountsAsWaiting() {
        assertEquals(1, PicksWaiting.count(TREE, new CompanionGrowth(), 0, RelationshipTier.BONDED));
    }

    @Test
    void anUnknownPickOnAReachedTierStillCountsAsPicked() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "unloaded:perk");
        assertEquals(0, PicksWaiting.count(TREE, growth, 5, RelationshipTier.STRANGER));
    }

    @Test
    void crossingTheFirstUnlockLevelCountsOneTier() {
        assertEquals(0, PicksWaiting.combatTiersCrossed(TREE, 0, 4));
        assertEquals(1, PicksWaiting.combatTiersCrossed(TREE, 4, 5));
        assertEquals(1, PicksWaiting.combatTiersCrossed(TREE, 0, 5));
    }

    @Test
    void aJumpAcrossSeveralUnlockLevelsCountsEachOfThem() {
        assertEquals(2, PicksWaiting.combatTiersCrossed(TREE, 0, 10));
        assertEquals(1, PicksWaiting.combatTiersCrossed(TREE, 5, 10));
        assertEquals(2, PicksWaiting.combatTiersCrossed(TREE, 0, 50));
    }

    @Test
    void standingStillOrGoingBackwardCrossesNothing() {
        assertEquals(0, PicksWaiting.combatTiersCrossed(TREE, 10, 10));
        assertEquals(0, PicksWaiting.combatTiersCrossed(TREE, 10, 5));
    }

    @Test
    void onlyTheCombatMeterIsCountedByLevelCrossings() {
        TreeDefinition heartOnly = TestTrees.tree(TestTrees.heartTrack(
                TestTrees.bondTier(RelationshipTier.FRIEND, false, TestTrees.slot(GrowthLane.ALL, "test:a", "test:b"))));
        assertEquals(0, PicksWaiting.combatTiersCrossed(heartOnly, 0, 50));
    }
}
