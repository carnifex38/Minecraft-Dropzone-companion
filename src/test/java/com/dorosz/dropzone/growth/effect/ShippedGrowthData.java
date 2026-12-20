package com.dorosz.dropzone.growth.effect;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthLoader;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.social.RelationshipTier;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

final class ShippedGrowthData {
    static final Path GROWTH_DATA = Path.of("src/main/resources/data/dropzone/dropzone/growth");
    static final double NEAR = 25.0D;
    static final double FAR = 10_000.0D;

    private ShippedGrowthData() {}

    private static Map<String, JsonElement> readDirectory(String directory) {
        Map<String, JsonElement> files = new HashMap<>();
        try (Stream<Path> paths = Files.list(GROWTH_DATA.resolve(directory))) {
            for (Path path : paths.filter(candidate -> candidate.toString().endsWith(".json")).toList()) {
                String name = path.getFileName().toString();
                try (Reader reader = Files.newBufferedReader(path)) {
                    files.put("dropzone:" + name.substring(0, name.length() - ".json".length()), JsonParser.parseReader(reader));
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return files;
    }

    static GrowthDefinitions definitions(Set<String> loadedMods) {
        return GrowthLoader.load(readDirectory("rules"), readDirectory("perk"), readDirectory("tree"), loadedMods::contains).definitions();
    }

    static GrowthDefinitions definitions() {
        return definitions(Set.of("irons_spellbooks"));
    }

    static CompanionGrowth picks(String... trackTierPerk) {
        CompanionGrowth growth = new CompanionGrowth();
        for (String entry : trackTierPerk) {
            String[] parts = entry.split("/");
            growth.recordPick(parts[0], Integer.parseInt(parts[1]), "dropzone:" + parts[2]);
        }
        return growth;
    }

    static ActiveGrowth compile(GrowthDefinitions definitions, CompanionGrowth growth, int combatLevel, RelationshipTier bondTier) {
        return ActiveGrowthCompiler.compile(new ActiveGrowthCompiler.Inputs(
                definitions, definitions.defaultTree(), growth, combatLevel, bondTier, id -> true));
    }

    static ActiveGrowth compile(CompanionGrowth growth, int combatLevel, RelationshipTier bondTier) {
        return compile(definitions(), growth, combatLevel, bondTier);
    }

    static ConditionFacts facts(double healthFraction, double targetMaxHealth, boolean firstHit, double ownerDistanceSquared, boolean outOfCombat) {
        return new ConditionFacts(healthFraction, targetMaxHealth, firstHit, ownerDistanceSquared, outOfCombat);
    }

    static ConditionFacts calm() {
        return facts(1.0D, 20.0D, false, NEAR, true);
    }
}
