package com.dorosz.dropzone.growth.state;

import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.social.RelationshipTier;

public final class PicksWaiting {
    private PicksWaiting() {}

    public static int count(TreeDefinition tree, CompanionGrowth growth, int combatLevel, RelationshipTier bondTier) {
        int waiting = 0;
        for (TreeDefinition.Track track : tree.tracks()) {
            for (int index = 0; index < track.tiers().size(); index++) {
                TreeDefinition.Tier tier = track.tiers().get(index);
                if (!tier.secret()
                        && tier.unlock().isReached(track.meter(), combatLevel, bondTier)
                        && growth.pickAt(track.id(), index).isEmpty()) {
                    waiting++;
                }
            }
        }
        return waiting;
    }

    public static int combatTiersCrossed(TreeDefinition tree, int levelBefore, int levelAfter) {
        if (levelAfter <= levelBefore) {
            return 0;
        }
        int crossed = 0;
        for (TreeDefinition.Track track : tree.tracks()) {
            if (track.meter() != GrowthMeter.COMBAT_LEVEL) {
                continue;
            }
            for (TreeDefinition.Tier tier : track.tiers()) {
                int unlockLevel = tier.unlock().level();
                if (!tier.secret() && unlockLevel > levelBefore && unlockLevel <= levelAfter) {
                    crossed++;
                }
            }
        }
        return crossed;
    }
}
