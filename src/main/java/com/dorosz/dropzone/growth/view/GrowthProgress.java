package com.dorosz.dropzone.growth.view;

import java.util.Optional;

import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;

public record GrowthProgress(Optional<NextPick> nextCombat, Optional<NextPick> nextBond) {
    public record NextPick(String trackId, TreeDefinition.Unlock unlock) {}

    public static GrowthProgress of(GrowthTreeView view) {
        Optional<NextPick> nextCombat = Optional.empty();
        Optional<NextPick> nextBond = Optional.empty();
        for (GrowthTreeView.TrackView track : view.tracks()) {
            Optional<NextPick> next = Optional.empty();
            for (GrowthTreeView.TierView tier : track.tiers()) {
                if (tier.secret()) {
                    continue;
                }
                if (next.isEmpty() && tier.state() == GrowthTreeView.TierState.LOCKED) {
                    next = Optional.of(new NextPick(track.id(), tier.unlock()));
                }
            }
            if (track.meter() == GrowthMeter.COMBAT_LEVEL && nextCombat.isEmpty()) {
                nextCombat = next;
            } else if (track.meter() == GrowthMeter.BOND && nextBond.isEmpty()) {
                nextBond = next;
            }
        }
        return new GrowthProgress(nextCombat, nextBond);
    }
}
