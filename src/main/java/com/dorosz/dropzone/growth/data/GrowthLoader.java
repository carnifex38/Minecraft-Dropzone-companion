package com.dorosz.dropzone.growth.data;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

import com.google.gson.JsonElement;

public final class GrowthLoader {
    private GrowthLoader() {}

    public record Result(GrowthDefinitions definitions, List<String> problems, List<String> warnings) {}

    public static Result load(
            Map<String, JsonElement> rulesJson,
            Map<String, JsonElement> perksJson,
            Map<String, JsonElement> treesJson,
            Predicate<String> modLoaded
    ) {
        List<String> problems = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        GrowthRules rules = loadRules(rulesJson, problems);

        Map<String, PerkDefinition> perks = new TreeMap<>();
        Set<String> unavailable = new HashSet<>();
        for (Map.Entry<String, JsonElement> entry : new TreeMap<>(perksJson).entrySet()) {
            GrowthJson.parsePerk(entry.getKey(), entry.getValue(), problems).ifPresent(perk -> {
                perks.put(perk.id(), perk);
                if (perk.requiresMod().isPresent() && !modLoaded.test(perk.requiresMod().get())) {
                    unavailable.add(perk.id());
                }
            });
        }

        Map<String, TreeDefinition> trees = new TreeMap<>();
        for (Map.Entry<String, JsonElement> entry : new TreeMap<>(treesJson).entrySet()) {
            GrowthJson.parseTree(entry.getKey(), entry.getValue(), problems).ifPresent(tree -> trees.put(tree.id(), tree));
        }

        Set<String> placedPerks = new HashSet<>();
        for (TreeDefinition tree : trees.values()) {
            for (String perkId : tree.perkIds()) {
                placedPerks.add(perkId);
                if (!perks.containsKey(perkId)) {
                    warnings.add("tree " + tree.id() + " names perk " + perkId + " which is not loaded; the option stays inert");
                }
            }
        }
        for (String perkId : perks.keySet()) {
            if (!placedPerks.contains(perkId)) {
                warnings.add("perk " + perkId + " is in no loaded tree");
            }
        }

        GrowthDefinitions definitions = new GrowthDefinitions(rules, perks, trees, unavailable, 0L);
        return new Result(definitions, List.copyOf(problems), List.copyOf(warnings));
    }

    private static GrowthRules loadRules(Map<String, JsonElement> rulesJson, List<String> problems) {
        JsonElement rules = rulesJson.get(GrowthDefinitions.DEFAULT_RULES_ID);
        if (rules == null) {
            problems.add("rules: " + GrowthDefinitions.DEFAULT_RULES_ID + " is missing, growth is disabled");
            return GrowthRules.DISABLED;
        }
        return GrowthJson.parseRules(rules, problems);
    }
}
