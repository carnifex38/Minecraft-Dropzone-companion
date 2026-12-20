package com.dorosz.dropzone.growth.data;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;

public final class TreeValidator {
    private TreeValidator() {}

    public static List<String> validate(TreeDefinition tree) {
        List<String> problems = new ArrayList<>();
        if (tree.id().isEmpty() || tree.id().length() > TreeDefinition.MAX_ID_LENGTH) {
            problems.add("tree id must be 1 to " + TreeDefinition.MAX_ID_LENGTH + " characters");
        }
        if (tree.tracks().isEmpty()) {
            problems.add("tree has no tracks");
        }
        Set<String> trackIds = new HashSet<>();
        Set<String> perkIds = new HashSet<>();
        for (int trackIndex = 0; trackIndex < tree.tracks().size(); trackIndex++) {
            TreeDefinition.Track track = tree.tracks().get(trackIndex);
            String where = "track " + trackIndex;
            if (track.id().isBlank() || !trackIds.add(track.id())) {
                problems.add(where + " has a blank or repeated id");
            }
            validateTrack(track, where, perkIds, problems);
        }
        return problems;
    }

    private static void validateTrack(TreeDefinition.Track track, String where, Set<String> perkIds, List<String> problems) {
        if (track.tiers().isEmpty()) {
            problems.add(where + " has no tiers");
        }
        int previousKey = Integer.MIN_VALUE;
        for (int tierIndex = 0; tierIndex < track.tiers().size(); tierIndex++) {
            TreeDefinition.Tier tier = track.tiers().get(tierIndex);
            String tierWhere = where + " tier " + tierIndex;
            validateUnlock(track.meter(), tier.unlock(), tierWhere, problems);
            int key = tier.unlock().sortKey();
            if (key < previousKey) {
                problems.add(tierWhere + " unlocks before the tier above it");
            }
            previousKey = Math.max(previousKey, key);
            if (tier.secret() && tierIndex == 0) {
                problems.add(tierWhere + " is secret but has no tier before it to reveal it");
            }
            validateSlots(tier, tierWhere, perkIds, problems);
        }
    }

    private static void validateUnlock(GrowthMeter meter, TreeDefinition.Unlock unlock, String where, List<String> problems) {
        switch (meter) {
            case COMBAT_LEVEL -> {
                if (unlock.tier().isPresent() || unlock.level() < 1) {
                    problems.add(where + " needs a combat level of 1 or more as its unlock");
                }
            }
            case BOND -> {
                if (unlock.tier().isEmpty()) {
                    problems.add(where + " needs a relationship tier name as its unlock");
                }
            }
        }
    }

    private static void validateSlots(TreeDefinition.Tier tier, String where, Set<String> perkIds, List<String> problems) {
        if (tier.slots().isEmpty()) {
            problems.add(where + " has no slots");
        }
        Set<GrowthLane> laneSlots = EnumSet.noneOf(GrowthLane.class);
        boolean hasSharedSlot = false;
        boolean hasLaneSlot = false;
        for (int slotIndex = 0; slotIndex < tier.slots().size(); slotIndex++) {
            TreeDefinition.Slot slot = tier.slots().get(slotIndex);
            String slotWhere = where + " slot " + slotIndex;
            if (slot.lane() == GrowthLane.ALL) {
                hasSharedSlot = true;
            } else {
                hasLaneSlot = true;
                if (!laneSlots.add(slot.lane())) {
                    problems.add(slotWhere + " repeats the " + slot.lane().jsonName() + " lane");
                }
            }
            if (slot.options().size() != TreeDefinition.Slot.OPTIONS_PER_SLOT) {
                problems.add(slotWhere + " must hold exactly " + TreeDefinition.Slot.OPTIONS_PER_SLOT + " options");
            }
            for (TreeDefinition.Option option : slot.options()) {
                if (option.perkId().isBlank()) {
                    problems.add(slotWhere + " has an option without a perk id");
                } else if (!perkIds.add(option.perkId())) {
                    problems.add(slotWhere + " uses perk " + option.perkId() + " a second time in the tree");
                }
            }
        }
        if (hasSharedSlot && hasLaneSlot) {
            problems.add(where + " mixes shared and lane slots");
        }
    }
}
