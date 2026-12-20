package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.PicksWaiting;
import com.dorosz.dropzone.social.RelationshipTier;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class ShippedCombatXpTest {
    private static final Path PERSONALITIES = Path.of("src/main/resources/data/dropzone/personality");
    private static final String PICK_WAITING_KEY = "event.growth_pick_waiting";

    private static TreeDefinition shippedTree() {
        GrowthDefinitions definitions = ShippedGrowthData.definitions();
        return definitions.defaultTree().orElseThrow();
    }

    @Test
    void eachShippedCombatTierIsCrossedOnceAtItsOwnLevel() {
        TreeDefinition tree = shippedTree();
        for (int level : List.of(5, 10, 15, 20, 25)) {
            assertEquals(1, PicksWaiting.combatTiersCrossed(tree, level - 1, level), "level " + level);
            assertEquals(0, PicksWaiting.combatTiersCrossed(tree, level, level + 1), "level " + (level + 1));
        }
        assertEquals(5, PicksWaiting.combatTiersCrossed(tree, 0, 50));
    }

    @Test
    void aBondedCompanionAtLevelTwentyFiveHasNineShippedPicksWaiting() {
        assertEquals(9, PicksWaiting.count(shippedTree(), new CompanionGrowth(), 25, RelationshipTier.BONDED));
    }

    @Test
    void everyShippedPersonalityHasAPickWaitingPoolOfPlainLines() throws IOException {
        List<Path> files;
        try (Stream<Path> paths = Files.list(PERSONALITIES)) {
            files = paths.filter(path -> path.toString().endsWith(".json")).toList();
        }
        assertEquals(10, files.size());
        for (Path file : files) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject pool = root.getAsJsonObject("dialogue_pools").getAsJsonObject(PICK_WAITING_KEY);
                assertTrue(pool != null, file.getFileName() + " has no " + PICK_WAITING_KEY);
                JsonArray lines = pool.getAsJsonArray("any");
                assertTrue(lines != null && lines.size() >= 3, file.getFileName() + " needs three or more lines");
                for (var line : lines) {
                    String text = line.getAsString();
                    assertTrue(!text.isBlank() && text.indexOf('%') < 0, file.getFileName() + " has an unusable line: " + text);
                }
            }
        }
    }
}
