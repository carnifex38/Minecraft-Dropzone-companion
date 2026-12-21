package com.dorosz.dropzone.ai.combat;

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

class CalmUntilProvokedTagFileTest {
    private static final Path TAG = Path.of("src/main/resources/data/dropzone/tags/entity_type/calm_until_provoked.json");
    private static final Pattern ENTRY = Pattern.compile("#?[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Set<String> ALWAYS_HOSTILE = Set.of(
            "minecraft:zombie", "minecraft:skeleton", "minecraft:creeper", "minecraft:spider", "minecraft:cave_spider", "minecraft:piglin_brute",
            "minecraft:witch", "minecraft:blaze", "minecraft:ghast"
    );

    private static List<String> entries() throws IOException {
        try (Reader reader = Files.newBufferedReader(TAG)) {
            JsonObject tag = JsonParser.parseReader(reader).getAsJsonObject();
            List<String> ids = new ArrayList<>();
            for (JsonElement value : tag.getAsJsonArray("values")) {
                ids.add(value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString());
            }
            return ids;
        }
    }

    @Test
    void theTagParsesWithWellFormedUniqueEntries() throws IOException {
        List<String> ids = entries();

        assertFalse(ids.isEmpty(), "the tag lists nothing");
        assertEquals(new HashSet<>(ids).size(), ids.size(), "the tag lists an entry twice");
        for (String id : ids) {
            assertTrue(ENTRY.matcher(id).matches(), "malformed entry " + id);
        }
    }

    @Test
    void theTagListsTheRegularPiglinBecauseItIsNotAVanillaNeutralMob() throws IOException {
        assertTrue(entries().contains("minecraft:piglin"), "the regular piglin has no NeutralMob interface and needs the tag");
    }

    @Test
    void theTagNeverListsAMobThatIsHostileOnSight() throws IOException {
        for (String id : entries()) {
            assertFalse(ALWAYS_HOSTILE.contains(id), id + " attacks without provocation and must not be spared");
        }
    }
}
