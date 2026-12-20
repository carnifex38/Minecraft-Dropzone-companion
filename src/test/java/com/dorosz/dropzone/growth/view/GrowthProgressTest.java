package com.dorosz.dropzone.growth.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.social.RelationshipTier;

class GrowthProgressTest {
    private static TreeDefinition.Slot slot(String first, String second) {
        return new TreeDefinition.Slot(GrowthLane.ALL, Optional.empty(), List.of(
                new TreeDefinition.Option(first, Optional.empty()),
                new TreeDefinition.Option(second, Optional.empty())
        ));
    }

    private static TreeDefinition tree() {
        return new TreeDefinition("test:tree", List.of(
                new TreeDefinition.Track("combat", GrowthMeter.COMBAT_LEVEL, List.of(
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(5), false, List.of(slot("test:tough", "test:fierce"))),
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(10), false, List.of(slot("test:opening", "test:footing")))
                )),
                new TreeDefinition.Track("heart", GrowthMeter.BOND, List.of(
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atTier(RelationshipTier.FRIEND), false, List.of(slot("test:eager", "test:sturdy"))),
                        new TreeDefinition.Tier(TreeDefinition.Unlock.atTier(RelationshipTier.BONDED), true, List.of(slot("test:spouse", "test:sworn")))
                ))
        ));
    }

    private static GrowthProgress progress(CompanionGrowth growth, int level, RelationshipTier bond) {
        GrowthTreeView view = GrowthTreeView.build(
                true, tree(), growth, new GrowthPicks.Standing(level, bond, EnumSet.of(GrowthLane.ALL)), perk -> true);
        return GrowthProgress.of(view);
    }

    @Test
    void aFreshCompanionNamesTheFirstLockedTierOfEachTrack() {
        GrowthProgress progress = progress(new CompanionGrowth(), 1, RelationshipTier.STRANGER);
        assertEquals(0, progress.chosen());
        assertEquals(3, progress.total());
        assertEquals(5, progress.nextCombat().orElseThrow().unlock().level());
        assertEquals("combat", progress.nextCombat().orElseThrow().trackId());
        assertEquals(RelationshipTier.FRIEND, progress.nextBond().orElseThrow().unlock().tier().orElseThrow());
    }

    @Test
    void aReachedTierIsWaitingNotNextSoTheNextPickMovesOnToTheTierAbove() {
        GrowthProgress progress = progress(new CompanionGrowth(), 5, RelationshipTier.STRANGER);
        assertEquals(10, progress.nextCombat().orElseThrow().unlock().level());
    }

    @Test
    void chosenPicksAreCountedAndAFullyReachedTrackHasNoNextPick() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "test:tough");
        growth.recordPick("combat", 1, "test:opening");
        GrowthProgress progress = progress(growth, 10, RelationshipTier.STRANGER);
        assertEquals(2, progress.chosen());
        assertTrue(progress.nextCombat().isEmpty());
        assertTrue(progress.nextBond().isPresent());
    }

    @Test
    void theSecretTierIsNeverCountedOrNamedAsTheNextPick() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 0, "test:eager");
        GrowthProgress progress = progress(growth, 1, RelationshipTier.FRIEND);
        assertEquals(1, progress.chosen());
        assertEquals(3, progress.total());
        assertTrue(progress.nextBond().isEmpty());
    }
}
