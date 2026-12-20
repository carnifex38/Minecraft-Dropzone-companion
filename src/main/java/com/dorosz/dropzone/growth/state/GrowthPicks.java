package com.dorosz.dropzone.growth.state;

import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.social.RelationshipTier;

public final class GrowthPicks {
    private GrowthPicks() {}

    public enum Result {
        OK,
        GROWTH_DISABLED,
        UNKNOWN_TRACK,
        UNKNOWN_TIER,
        UNKNOWN_SLOT,
        UNKNOWN_OPTION,
        TIER_LOCKED,
        ALREADY_PICKED,
        PREVIOUS_TIER_UNPICKED,
        LANE_INACTIVE,
        PERK_UNAVAILABLE
    }

    public record Request(String trackId, int tierIndex, int slotIndex, int optionIndex) {}

    public record Standing(int combatLevel, RelationshipTier bondTier, Set<GrowthLane> activeLanes) {
        public Standing {
            activeLanes = Set.copyOf(activeLanes);
        }
    }

    public static Result check(
            boolean growthEnabled,
            TreeDefinition tree,
            Standing standing,
            CompanionGrowth growth,
            Predicate<String> perkUsable,
            Request request
    ) {
        if (!growthEnabled) {
            return Result.GROWTH_DISABLED;
        }
        Optional<TreeDefinition.Track> track = tree.track(request.trackId());
        if (track.isEmpty()) {
            return Result.UNKNOWN_TRACK;
        }
        if (request.tierIndex() < 0 || request.tierIndex() >= track.get().tiers().size()) {
            return Result.UNKNOWN_TIER;
        }
        TreeDefinition.Tier tier = track.get().tiers().get(request.tierIndex());
        if (request.slotIndex() < 0 || request.slotIndex() >= tier.slots().size()) {
            return Result.UNKNOWN_SLOT;
        }
        TreeDefinition.Slot slot = tier.slots().get(request.slotIndex());
        if (request.optionIndex() < 0 || request.optionIndex() >= slot.options().size()) {
            return Result.UNKNOWN_OPTION;
        }
        if (!tier.unlock().isReached(track.get().meter(), standing.combatLevel(), standing.bondTier())) {
            return Result.TIER_LOCKED;
        }
        if (growth.pickAt(request.trackId(), request.tierIndex()).isPresent()) {
            return Result.ALREADY_PICKED;
        }
        if (request.tierIndex() > 0 && growth.pickAt(request.trackId(), request.tierIndex() - 1).isEmpty()) {
            return Result.PREVIOUS_TIER_UNPICKED;
        }
        if (slot.lane() != GrowthLane.ALL && !standing.activeLanes().contains(slot.lane())) {
            return Result.LANE_INACTIVE;
        }
        if (!perkUsable.test(slot.options().get(request.optionIndex()).perkId())) {
            return Result.PERK_UNAVAILABLE;
        }
        return Result.OK;
    }

    public static Result pick(
            boolean growthEnabled,
            TreeDefinition tree,
            Standing standing,
            CompanionGrowth growth,
            Predicate<String> perkUsable,
            Request request
    ) {
        Result result = check(growthEnabled, tree, standing, growth, perkUsable, request);
        if (result == Result.OK) {
            String perkId = tree.track(request.trackId()).orElseThrow().tiers().get(request.tierIndex())
                    .slots().get(request.slotIndex()).options().get(request.optionIndex()).perkId();
            growth.recordPick(request.trackId(), request.tierIndex(), perkId);
        }
        return result;
    }
}
