package com.dorosz.dropzone.growth;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.growth.state.GrowthPicks;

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

    public static int addCombatXp(CompanionEntity companion, int amount) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        int total = companion.growth().addCombatXp(amount, GrowthLevels.maxXp(definitions.rules().maxLevel()));
        companion.growthRuntime().refreshIfStale(companion);
        return total;
    }

    public static void resetPicks(CompanionEntity companion) {
        companion.growth().clearPicks();
        companion.growthRuntime().refreshIfStale(companion);
    }
}
