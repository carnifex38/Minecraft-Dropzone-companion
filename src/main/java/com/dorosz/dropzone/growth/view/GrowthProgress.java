package com.dorosz.dropzone.growth.view;

import java.util.Optional;

import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;

public record GrowthProgress(int chosen, int total, Optional<NextPick> nextCombat, Optional<NextPick> nextBond) {
    public record NextPick(String trackId, TreeDefinition.Unlock unlock) {}

    public static GrowthProgress of(GrowthTreeView view) {
        int chosen = 0;
        int total = 0;
        Optional<NextPick> nextCombat = Optional.empty();
        Optional<NextPick> nextBond = Optional.empty();
        for (GrowthTreeView.TrackView track : view.tracks()) {
            Optional<NextPick> next = Optional.empty();
            for (GrowthTreeView.TierView tier : track.tiers()) {
                if (tier.secret()) {
                    continue;
                }
                total++;
                if (tier.state() == GrowthTreeView.TierState.PICKED) {
                    chosen++;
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
        return new GrowthProgress(chosen, total, nextCombat, nextBond);
    }
}
