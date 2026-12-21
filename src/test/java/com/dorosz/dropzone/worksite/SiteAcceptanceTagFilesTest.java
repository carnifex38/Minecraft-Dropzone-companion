package com.dorosz.dropzone.worksite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class SiteAcceptanceTagFilesTest {
    private static final Path TAGS = Path.of("src/main/resources/data/dropzone/tags/item");
    private static final Pattern ENTRY = Pattern.compile("#?[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final List<String> TAG_NAMES = List.of(
            "site_farming", "site_wood_cutting", "site_mining", "site_mining_quarry", "site_fishing", "site_husbandry"
    );
    private static final Set<String> LOOT = Set.of(
            "minecraft:rotten_flesh", "minecraft:bone", "minecraft:spider_eye", "minecraft:string", "minecraft:gunpowder", "minecraft:arrow",
            "minecraft:poisonous_potato", "minecraft:lily_pad", "minecraft:bowl", "minecraft:ink_sac"
    );

    private static List<String> entries(String name) throws IOException {
        try (Reader reader = Files.newBufferedReader(TAGS.resolve(name + ".json"))) {
            JsonObject tag = JsonParser.parseReader(reader).getAsJsonObject();
            List<String> ids = new ArrayList<>();
            for (JsonElement value : tag.getAsJsonArray("values")) {
                ids.add(value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString());
            }
            return ids;
        }
    }

    @Test
    void everySiteTagParsesWithWellFormedUniqueEntries() throws IOException {
        for (String name : TAG_NAMES) {
            List<String> ids = entries(name);
            assertFalse(ids.isEmpty(), name + " lists nothing");
            assertEquals(new HashSet<>(ids).size(), ids.size(), name + " lists an entry twice");
            for (String id : ids) {
                assertTrue(ENTRY.matcher(id).matches(), name + " has a malformed entry " + id);
            }
        }
    }

    @Test
    void noSiteTagAcceptsTheLootThatMotivatedThem() throws IOException {
        for (String name : TAG_NAMES) {
            for (String id : entries(name)) {
                assertFalse(LOOT.contains(id), name + " lists loot item " + id);
            }
        }
    }

    @Test
    void stoneIsOnlyEverAQuarryOutput() throws IOException {
        for (String name : TAG_NAMES) {
            if (name.equals("site_mining_quarry")) {
                continue;
            }
            List<String> ids = entries(name);
            assertFalse(ids.contains("minecraft:cobblestone"), name + " lists cobblestone");
            assertFalse(ids.contains("minecraft:dirt"), name + " lists dirt");
            assertFalse(ids.contains("#c:cobblestones"), name + " lists the cobblestones tag");
        }
        assertTrue(entries("site_mining_quarry").contains("#c:cobblestones") || entries("site_mining_quarry").contains("minecraft:dirt"));
    }

    @Test
    void everyJobKeepsItsOwnTools() throws IOException {
        assertTrue(entries("site_farming").contains("#minecraft:hoes"));
        assertTrue(entries("site_wood_cutting").contains("#minecraft:axes"));
        assertTrue(entries("site_mining").contains("#minecraft:pickaxes"));
        assertTrue(entries("site_fishing").contains("minecraft:fishing_rod"));
        assertTrue(entries("site_husbandry").contains("minecraft:shears"));
    }
}
