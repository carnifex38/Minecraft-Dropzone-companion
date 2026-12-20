package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthLoader;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

class GrowthLoaderTest {
    private static final Path GROWTH_DATA = Path.of("src/main/resources/data/dropzone/dropzone/growth");

    private static Map<String, JsonElement> readDirectory(String directory) throws IOException {
        Map<String, JsonElement> files = new HashMap<>();
        try (Stream<Path> paths = Files.list(GROWTH_DATA.resolve(directory))) {
            for (Path path : paths.filter(candidate -> candidate.toString().endsWith(".json")).toList()) {
                String name = path.getFileName().toString();
                try (Reader reader = Files.newBufferedReader(path)) {
                    files.put("dropzone:" + name.substring(0, name.length() - ".json".length()), JsonParser.parseReader(reader));
                }
            }
        }
        return files;
    }

    private static GrowthLoader.Result loadShippedData(Set<String> loadedMods) throws IOException {
        return GrowthLoader.load(readDirectory("rules"), readDirectory("perk"), readDirectory("tree"), loadedMods::contains);
    }

    @Test
    void theShippedDataLoadsWithoutProblemsOrWarnings() throws IOException {
        GrowthLoader.Result result = loadShippedData(Set.of("irons_spellbooks"));
        assertEquals(List.of(), result.problems());
        assertEquals(List.of(), result.warnings());
        GrowthDefinitions definitions = result.definitions();
        assertTrue(definitions.rules().enabled());
        assertEquals(32, definitions.perks().size());
        assertEquals(1, definitions.trees().size());
        assertTrue(definitions.defaultTree().isPresent());
        assertEquals(Set.of(), definitions.unavailablePerks());
    }

    @Test
    void everyShippedPerkSitsInTheDefaultTreeExactlyOnce() throws IOException {
        GrowthDefinitions definitions = loadShippedData(Set.of("irons_spellbooks")).definitions();
        TreeDefinition tree = definitions.defaultTree().orElseThrow();
        assertEquals(definitions.perks().keySet(), tree.perkIds());
    }

    @Test
    void theShippedTreeHasTheDesignedShape() throws IOException {
        TreeDefinition tree = loadShippedData(Set.of()).definitions().defaultTree().orElseThrow();
        TreeDefinition.Track combat = tree.track("combat").orElseThrow();
        assertEquals(GrowthMeter.COMBAT_LEVEL, combat.meter());
        assertEquals(List.of(5, 10, 15, 20, 25), combat.tiers().stream().map(tier -> tier.unlock().level()).toList());
        assertEquals(List.of(1, 3, 1, 3, 3), combat.tiers().stream().map(tier -> tier.slots().size()).toList());
        TreeDefinition.Track heart = tree.track("heart").orElseThrow();
        assertEquals(GrowthMeter.BOND, heart.meter());
        assertEquals(5, heart.tiers().size());
        assertTrue(heart.tiers().get(4).secret());
        assertTrue(heart.tiers().get(4).slots().get(0).options().stream().allMatch(option -> option.offer().isPresent()));
    }

    @Test
    void magicPerksAreUnavailableWithoutIronsSpellbooks() throws IOException {
        GrowthDefinitions definitions = loadShippedData(Set.of()).definitions();
        assertEquals(
                Set.of("dropzone:deep_well", "dropzone:quick_study", "dropzone:arcane_efficiency", "dropzone:mana_surge"),
                definitions.unavailablePerks()
        );
        assertFalse(definitions.isPerkUsable("dropzone:deep_well"));
        assertTrue(definitions.isPerkUsable("dropzone:tough"));
        assertTrue(definitions.perk("dropzone:deep_well").isPresent());
    }

    @Test
    void aMissingRulesFileDisablesGrowthButKeepsTheDefinitions() throws IOException {
        GrowthLoader.Result result = GrowthLoader.load(Map.of(), readDirectory("perk"), readDirectory("tree"), mod -> true);
        assertFalse(result.definitions().rules().enabled());
        assertTrue(result.problems().stream().anyMatch(problem -> problem.contains("missing")));
        assertEquals(32, result.definitions().perks().size());
    }

    @Test
    void aTreeNamingAnUnloadedPerkIsKeptAndWarnedAbout() throws IOException {
        Map<String, JsonElement> perks = readDirectory("perk");
        perks.remove("dropzone:fierce");
        GrowthLoader.Result result = GrowthLoader.load(readDirectory("rules"), perks, readDirectory("tree"), mod -> true);
        assertTrue(result.definitions().defaultTree().isPresent());
        assertTrue(result.warnings().stream().anyMatch(warning -> warning.contains("dropzone:fierce") && warning.contains("inert")));
        assertFalse(result.definitions().isPerkUsable("dropzone:fierce"));
    }

    @Test
    void aPerkInNoTreeIsWarnedAboutButStillLoaded() throws IOException {
        Map<String, JsonElement> perks = readDirectory("perk");
        perks.put("dropzone:orphan", JsonParser.parseString("{\"format\": 1, \"effects\": []}"));
        GrowthLoader.Result result = GrowthLoader.load(readDirectory("rules"), perks, readDirectory("tree"), mod -> true);
        PerkDefinition orphan = result.definitions().perk("dropzone:orphan").orElseThrow();
        assertEquals("dropzone:orphan", orphan.id());
        assertTrue(result.warnings().stream().anyMatch(warning -> warning.contains("dropzone:orphan") && warning.contains("no loaded tree")));
    }

    @Test
    void aBrokenPerkIsSkippedWithoutStoppingTheRest() throws IOException {
        Map<String, JsonElement> perks = readDirectory("perk");
        perks.put("dropzone:tough", JsonParser.parseString("{\"format\": 1, \"effects\": [{\"type\": \"dropzone:nonsense\"}]}"));
        GrowthLoader.Result result = GrowthLoader.load(readDirectory("rules"), perks, readDirectory("tree"), mod -> true);
        assertEquals(31, result.definitions().perks().size());
        assertTrue(result.problems().stream().anyMatch(problem -> problem.contains("dropzone:tough")));
        assertTrue(result.definitions().defaultTree().isPresent());
    }

    @Test
    void revisionsAreAssignedByTheRegistryNotTheLoader() throws IOException {
        GrowthDefinitions loaded = loadShippedData(Set.of()).definitions();
        assertEquals(0L, loaded.revision());
        assertEquals(7L, loaded.withRevision(7L).revision());
        assertEquals(loaded.perks(), loaded.withRevision(7L).perks());
    }
}
