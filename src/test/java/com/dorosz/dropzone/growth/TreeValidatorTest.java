package com.dorosz.dropzone.growth;

import static com.dorosz.dropzone.growth.TestTrees.bondTier;
import static com.dorosz.dropzone.growth.TestTrees.combatTier;
import static com.dorosz.dropzone.growth.TestTrees.combatTrack;
import static com.dorosz.dropzone.growth.TestTrees.heartTrack;
import static com.dorosz.dropzone.growth.TestTrees.option;
import static com.dorosz.dropzone.growth.TestTrees.slot;
import static com.dorosz.dropzone.growth.TestTrees.tree;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.data.TreeValidator;
import com.dorosz.dropzone.social.RelationshipTier;

class TreeValidatorTest {
    private static boolean mentions(List<String> problems, String fragment) {
        return problems.stream().anyMatch(problem -> problem.contains(fragment));
    }

    @Test
    void aWellFormedTreeHasNoProblems() {
        assertEquals(List.of(), TreeValidator.validate(TestTrees.smallTree()));
    }

    @Test
    void tiersMayShareAnUnlockButNeverUnlockEarlier() {
        TreeDefinition shared = tree(heartTrack(
                bondTier(RelationshipTier.BONDED, false, slot(GrowthLane.ALL, "a:one", "a:two")),
                bondTier(RelationshipTier.BONDED, false, slot(GrowthLane.ALL, "a:three", "a:four"))
        ));
        assertEquals(List.of(), TreeValidator.validate(shared));

        TreeDefinition falling = tree(combatTrack(
                combatTier(10, slot(GrowthLane.ALL, "a:one", "a:two")),
                combatTier(5, slot(GrowthLane.ALL, "a:three", "a:four"))
        ));
        assertTrue(mentions(TreeValidator.validate(falling), "unlocks before"));
    }

    @Test
    void aSlotMustHoldExactlyTwoOptions() {
        TreeDefinition.Slot single = new TreeDefinition.Slot(GrowthLane.ALL, Optional.empty(), List.of(option("a:one")));
        TreeDefinition.Slot triple = new TreeDefinition.Slot(
                GrowthLane.ALL, Optional.empty(), List.of(option("a:one"), option("a:two"), option("a:three")));
        assertTrue(mentions(TreeValidator.validate(tree(combatTrack(combatTier(5, single)))), "exactly 2 options"));
        assertTrue(mentions(TreeValidator.validate(tree(combatTrack(combatTier(5, triple)))), "exactly 2 options"));
    }

    @Test
    void aPerkMayAppearOnlyOnceInATree() {
        TreeDefinition repeated = tree(combatTrack(
                combatTier(5, slot(GrowthLane.ALL, "a:one", "a:two")),
                combatTier(10, slot(GrowthLane.ALL, "a:two", "a:three"))
        ));
        assertTrue(mentions(TreeValidator.validate(repeated), "a:two"));
    }

    @Test
    void laneSlotsMustBeDistinctAndCannotMixWithSharedSlots() {
        TreeDefinition repeatedLane = tree(combatTrack(combatTier(5,
                slot(GrowthLane.MELEE, "a:one", "a:two"), slot(GrowthLane.MELEE, "a:three", "a:four"))));
        assertTrue(mentions(TreeValidator.validate(repeatedLane), "repeats the melee lane"));

        TreeDefinition mixed = tree(combatTrack(combatTier(5,
                slot(GrowthLane.ALL, "a:one", "a:two"), slot(GrowthLane.MELEE, "a:three", "a:four"))));
        assertTrue(mentions(TreeValidator.validate(mixed), "mixes shared and lane slots"));
    }

    @Test
    void severalSharedSlotsFormAThemedTier() {
        TreeDefinition themed = tree(combatTrack(combatTier(25,
                slot(GrowthLane.ALL, "a:one", "a:two"), slot(GrowthLane.ALL, "a:three", "a:four"))));
        assertEquals(List.of(), TreeValidator.validate(themed));
    }

    @Test
    void theUnlockMustMatchTheTrackMeter() {
        TreeDefinition levelOnBond = tree(heartTrack(
                new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(5), false, List.of(slot(GrowthLane.ALL, "a:one", "a:two")))));
        assertTrue(mentions(TreeValidator.validate(levelOnBond), "relationship tier name"));

        TreeDefinition tierOnCombat = tree(combatTrack(
                bondTier(RelationshipTier.FRIEND, false, slot(GrowthLane.ALL, "a:one", "a:two"))));
        assertTrue(mentions(TreeValidator.validate(tierOnCombat), "combat level"));

        TreeDefinition zeroLevel = tree(combatTrack(combatTier(0, slot(GrowthLane.ALL, "a:one", "a:two"))));
        assertTrue(mentions(TreeValidator.validate(zeroLevel), "combat level"));
    }

    @Test
    void aSecretTierNeedsATierBeforeIt() {
        TreeDefinition firstSecret = tree(heartTrack(
                bondTier(RelationshipTier.FRIEND, true, slot(GrowthLane.ALL, "a:one", "a:two"))));
        assertTrue(mentions(TreeValidator.validate(firstSecret), "secret"));
    }

    @Test
    void emptyStructuresAndBadIdsAreRejected() {
        assertTrue(mentions(TreeValidator.validate(new TreeDefinition("test:tree", List.of())), "no tracks"));
        assertTrue(mentions(TreeValidator.validate(tree(combatTrack())), "no tiers"));
        assertTrue(mentions(TreeValidator.validate(tree(combatTrack(combatTier(5)))), "no slots"));

        TreeDefinition longId = new TreeDefinition("x".repeat(TreeDefinition.MAX_ID_LENGTH + 1), TestTrees.smallTree().tracks());
        assertTrue(mentions(TreeValidator.validate(longId), "tree id"));

        TreeDefinition repeatedTrack = tree(
                combatTrack(combatTier(5, slot(GrowthLane.ALL, "a:one", "a:two"))),
                combatTrack(combatTier(5, slot(GrowthLane.ALL, "a:three", "a:four"))));
        assertTrue(mentions(TreeValidator.validate(repeatedTrack), "repeated id"));
    }
}
