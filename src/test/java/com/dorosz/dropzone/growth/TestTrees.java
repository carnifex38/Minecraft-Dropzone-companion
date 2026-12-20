package com.dorosz.dropzone.growth;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.social.RelationshipTier;

final class TestTrees {
    private TestTrees() {}

    static TreeDefinition.Option option(String perkId) {
        return new TreeDefinition.Option(perkId, Optional.empty());
    }

    static TreeDefinition.Slot slot(GrowthLane lane, String first, String second) {
        return new TreeDefinition.Slot(lane, Optional.empty(), List.of(option(first), option(second)));
    }

    static TreeDefinition.Tier combatTier(int level, TreeDefinition.Slot... slots) {
        return new TreeDefinition.Tier(TreeDefinition.Unlock.atLevel(level), false, List.of(slots));
    }

    static TreeDefinition.Tier bondTier(RelationshipTier tier, boolean secret, TreeDefinition.Slot... slots) {
        return new TreeDefinition.Tier(TreeDefinition.Unlock.atTier(tier), secret, List.of(slots));
    }

    static TreeDefinition.Track combatTrack(TreeDefinition.Tier... tiers) {
        return new TreeDefinition.Track("combat", GrowthMeter.COMBAT_LEVEL, List.of(tiers));
    }

    static TreeDefinition.Track heartTrack(TreeDefinition.Tier... tiers) {
        return new TreeDefinition.Track("heart", GrowthMeter.BOND, List.of(tiers));
    }

    static TreeDefinition tree(TreeDefinition.Track... tracks) {
        return new TreeDefinition("test:tree", List.of(tracks));
    }

    static TreeDefinition smallTree() {
        return tree(
                combatTrack(
                        combatTier(5, slot(GrowthLane.ALL, "test:tough", "test:fierce")),
                        combatTier(10,
                                slot(GrowthLane.MELEE, "test:opening", "test:footing"),
                                slot(GrowthLane.RANGED, "test:draw", "test:arrows"))
                ),
                heartTrack(
                        bondTier(RelationshipTier.FRIEND, false, slot(GrowthLane.ALL, "test:cheerful", "test:sturdy")),
                        bondTier(RelationshipTier.BONDED, true, slot(GrowthLane.ALL, "test:spouse", "test:sworn"))
                )
        );
    }
}
