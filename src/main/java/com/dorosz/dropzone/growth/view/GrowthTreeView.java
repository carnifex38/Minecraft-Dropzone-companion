package com.dorosz.dropzone.growth.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthPicks;

public record GrowthTreeView(List<TrackView> tracks) {
    public static final boolean OFFERS_AVAILABLE = false;

    public enum TierState {
        PICKED,
        WAITING,
        QUEUED,
        LOCKED,
        HIDDEN
    }

    public enum OptionState {
        PICKED,
        NOT_CHOSEN,
        AVAILABLE,
        QUEUED,
        LOCKED,
        LANE_INACTIVE,
        UNAVAILABLE,
        DISABLED
    }

    public record OptionView(int index, String perkId, OptionState state, boolean hasOffer) {}

    public record SlotView(int index, GrowthLane lane, Optional<String> group, boolean laneActive, List<OptionView> options) {
        public SlotView {
            options = List.copyOf(options);
        }
    }

    public record TierView(int index, TierState state, TreeDefinition.Unlock unlock, boolean secret, List<SlotView> slots) {
        public TierView {
            slots = List.copyOf(slots);
        }

        public boolean isPickable() {
            return this.state == TierState.WAITING;
        }
    }

    public record TrackView(String id, GrowthMeter meter, int picksWaiting, List<TierView> tiers) {
        public TrackView {
            tiers = List.copyOf(tiers);
        }
    }

    public GrowthTreeView {
        tracks = List.copyOf(tracks);
    }

    public int picksWaiting() {
        return this.tracks.stream().mapToInt(TrackView::picksWaiting).sum();
    }

    public Optional<TierView> firstWaitingTier(String trackId) {
        return this.tracks.stream()
                .filter(track -> track.id().equals(trackId))
                .flatMap(track -> track.tiers().stream())
                .filter(TierView::isPickable)
                .findFirst();
    }

    public static GrowthTreeView build(
            boolean growthEnabled,
            TreeDefinition tree,
            CompanionGrowth growth,
            GrowthPicks.Standing standing,
            Predicate<String> perkUsable
    ) {
        List<TrackView> tracks = new ArrayList<>();
        for (TreeDefinition.Track track : tree.tracks()) {
            List<TierView> tiers = new ArrayList<>();
            int waiting = 0;
            for (int tierIndex = 0; tierIndex < track.tiers().size(); tierIndex++) {
                TreeDefinition.Tier tier = track.tiers().get(tierIndex);
                boolean picked = growth.pickAt(track.id(), tierIndex).isPresent();
                boolean previousPicked = tierIndex == 0 || growth.pickAt(track.id(), tierIndex - 1).isPresent();
                boolean reached = tier.unlock().isReached(track.meter(), standing.combatLevel(), standing.bondTier());
                TierState state = tierState(tier, picked, previousPicked, reached);
                if (!picked && reached && !tier.secret()) {
                    waiting++;
                }
                List<SlotView> slots = new ArrayList<>();
                for (int slotIndex = 0; slotIndex < tier.slots().size(); slotIndex++) {
                    TreeDefinition.Slot slot = tier.slots().get(slotIndex);
                    List<OptionView> options = new ArrayList<>();
                    for (int optionIndex = 0; optionIndex < slot.options().size(); optionIndex++) {
                        TreeDefinition.Option option = slot.options().get(optionIndex);
                        GrowthPicks.Result check = GrowthPicks.check(
                                growthEnabled, tree, standing, growth, perkUsable,
                                new GrowthPicks.Request(track.id(), tierIndex, slotIndex, optionIndex)
                        );
                        options.add(new OptionView(
                                optionIndex,
                                option.perkId(),
                                optionState(check, growth.pickAt(track.id(), tierIndex), option, !tier.secret() || OFFERS_AVAILABLE),
                                option.offer().isPresent()
                        ));
                    }
                    slots.add(new SlotView(
                            slotIndex,
                            slot.lane(),
                            slot.group(),
                            slot.lane() == GrowthLane.ALL || standing.activeLanes().contains(slot.lane()),
                            options
                    ));
                }
                tiers.add(new TierView(tierIndex, state, tier.unlock(), tier.secret(), slots));
            }
            tracks.add(new TrackView(track.id(), track.meter(), waiting, tiers));
        }
        return new GrowthTreeView(tracks);
    }

    private static TierState tierState(TreeDefinition.Tier tier, boolean picked, boolean previousPicked, boolean reached) {
        if (picked) {
            return TierState.PICKED;
        }
        if (tier.secret() && (!previousPicked || !OFFERS_AVAILABLE)) {
            return TierState.HIDDEN;
        }
        if (!reached) {
            return TierState.LOCKED;
        }
        return previousPicked ? TierState.WAITING : TierState.QUEUED;
    }

    private static OptionState optionState(
            GrowthPicks.Result check,
            Optional<String> pickedPerk,
            TreeDefinition.Option option,
            boolean offersUsable
    ) {
        return switch (check) {
            case OK -> option.offer().isPresent() && !offersUsable ? OptionState.LOCKED : OptionState.AVAILABLE;
            case ALREADY_PICKED -> pickedPerk.filter(option.perkId()::equals).isPresent() ? OptionState.PICKED : OptionState.NOT_CHOSEN;
            case PREVIOUS_TIER_UNPICKED -> OptionState.QUEUED;
            case LANE_INACTIVE -> OptionState.LANE_INACTIVE;
            case PERK_UNAVAILABLE -> OptionState.UNAVAILABLE;
            case GROWTH_DISABLED -> OptionState.DISABLED;
            default -> OptionState.LOCKED;
        };
    }
}
