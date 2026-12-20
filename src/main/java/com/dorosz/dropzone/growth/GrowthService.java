package com.dorosz.dropzone.growth;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CombatProgress;
import com.dorosz.dropzone.growth.state.CombatXpAward;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.state.PicksWaiting;

public final class GrowthService {
    private GrowthService() {}

    public static Optional<TreeDefinition> treeFor(CompanionGrowth growth, GrowthDefinitions definitions) {
        if (!growth.treeOverride().isEmpty()) {
            Optional<TreeDefinition> override = definitions.tree(growth.treeOverride());
            if (override.isPresent()) {
                return override;
            }
        }
        return definitions.defaultTree();
    }

    public static int combatLevel(CompanionGrowth growth, GrowthDefinitions definitions) {
        return GrowthLevels.levelForXp(growth.combatXp(), definitions.rules().maxLevel());
    }

    public static GrowthPicks.Standing standing(CompanionEntity companion, UUID ownerId, GrowthDefinitions definitions) {
        return new GrowthPicks.Standing(
                combatLevel(companion.growth(), definitions),
                companion.getRelationship(ownerId).tier(),
                GrowthLane.activeFor(companion.getProfile())
        );
    }

    public static GrowthPicks.Result check(CompanionEntity companion, UUID ownerId, GrowthPicks.Request request) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        Optional<TreeDefinition> tree = treeFor(companion.growth(), definitions);
        if (tree.isEmpty()) {
            return GrowthPicks.Result.UNKNOWN_TRACK;
        }
        return GrowthPicks.check(
                definitions.rules().enabled(),
                tree.get(),
                standing(companion, ownerId, definitions),
                companion.growth(),
                definitions::isPerkUsable,
                request
        );
    }

    public static Optional<TreeDefinition.Option> optionAt(CompanionEntity companion, GrowthPicks.Request request) {
        return treeFor(companion.growth(), GrowthRegistry.definitions())
                .flatMap(tree -> tree.track(request.trackId()))
                .filter(track -> request.tierIndex() >= 0 && request.tierIndex() < track.tiers().size())
                .map(track -> track.tiers().get(request.tierIndex()))
                .filter(tier -> request.slotIndex() >= 0 && request.slotIndex() < tier.slots().size())
                .map(tier -> tier.slots().get(request.slotIndex()))
                .filter(slot -> request.optionIndex() >= 0 && request.optionIndex() < slot.options().size())
                .map(slot -> slot.options().get(request.optionIndex()));
    }

    public static GrowthPicks.Result pick(CompanionEntity companion, UUID ownerId, GrowthPicks.Request request) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        Optional<TreeDefinition> tree = treeFor(companion.growth(), definitions);
        if (tree.isEmpty()) {
            return GrowthPicks.Result.UNKNOWN_TRACK;
        }
        GrowthPicks.Result result = GrowthPicks.pick(
                definitions.rules().enabled(),
                tree.get(),
                standing(companion, ownerId, definitions),
                companion.growth(),
                definitions::isPerkUsable,
                request
        );
        if (result == GrowthPicks.Result.OK) {
            companion.growthRuntime().refreshIfStale(companion);
        }
        return result;
    }

    public static CombatXpAward addCombatXp(CompanionEntity companion, int amount) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        int maxLevel = definitions.rules().maxLevel();
        int xpBefore = companion.growth().combatXp();
        int xpAfter = companion.growth().addCombatXp(amount, GrowthLevels.maxXp(maxLevel));
        int levelBefore = GrowthLevels.levelForXp(xpBefore, maxLevel);
        int levelAfter = GrowthLevels.levelForXp(xpAfter, maxLevel);
        int tiersUnlocked = treeFor(companion.growth(), definitions)
                .map(tree -> PicksWaiting.combatTiersCrossed(tree, levelBefore, levelAfter))
                .orElse(0);
        companion.growthRuntime().refreshIfStale(companion);
        return new CombatXpAward(xpBefore, xpAfter, levelBefore, levelAfter, tiersUnlocked);
    }

    public static CombatProgress progress(CompanionEntity companion) {
        return CombatProgress.of(companion.growth().combatXp(), GrowthRegistry.definitions().rules().maxLevel());
    }

    public static int picksWaiting(CompanionEntity companion, UUID ownerId) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        if (!definitions.rules().enabled()) {
            return 0;
        }
        return treeFor(companion.growth(), definitions)
                .map(tree -> PicksWaiting.count(
                        tree,
                        companion.growth(),
                        combatLevel(companion.growth(), definitions),
                        companion.getRelationship(ownerId).tier()))
                .orElse(0);
    }

    public static void resetPicks(CompanionEntity companion) {
        companion.growth().clearPicks();
        companion.growthRuntime().refreshIfStale(companion);
    }
}
