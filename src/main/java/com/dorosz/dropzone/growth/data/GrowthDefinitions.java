package com.dorosz.dropzone.growth.data;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record GrowthDefinitions(
        GrowthRules rules,
        Map<String, PerkDefinition> perks,
        Map<String, TreeDefinition> trees,
        Set<String> unavailablePerks,
        long revision
) {
    public static final String DEFAULT_RULES_ID = "dropzone:default";
    public static final String DEFAULT_TREE_ID = "dropzone:default";
    public static final GrowthDefinitions EMPTY = new GrowthDefinitions(GrowthRules.DISABLED, Map.of(), Map.of(), Set.of(), 0L);

    public GrowthDefinitions {
        perks = Map.copyOf(perks);
        trees = Map.copyOf(trees);
        unavailablePerks = Set.copyOf(unavailablePerks);
    }

    public Optional<PerkDefinition> perk(String perkId) {
        return Optional.ofNullable(this.perks.get(perkId));
    }

    public boolean isPerkUsable(String perkId) {
        return this.perks.containsKey(perkId) && !this.unavailablePerks.contains(perkId);
    }

    public Optional<TreeDefinition> tree(String treeId) {
        return Optional.ofNullable(this.trees.get(treeId));
    }

    public Optional<TreeDefinition> defaultTree() {
        return this.tree(DEFAULT_TREE_ID);
    }

    public GrowthDefinitions withRevision(long newRevision) {
        return new GrowthDefinitions(this.rules, this.perks, this.trees, this.unavailablePerks, newRevision);
    }
}
