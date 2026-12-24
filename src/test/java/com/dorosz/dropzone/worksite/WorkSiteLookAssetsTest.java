package com.dorosz.dropzone.worksite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class WorkSiteLookAssetsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/dropzone");
    private static final List<String> FACINGS = List.of("north", "east", "south", "west");
    private static final List<String> LOOKS = List.of(
            "mining", "wood_cutting", "farming", "husbandry", "fishing", "crafting", "cooking", "smelting", "storehouse"
    );

    private static JsonObject read(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Path assetPath(String folder, String id, String extension) {
        String[] parts = id.split(":");
        return Path.of("src/main/resources/assets", parts[0], folder, parts[1] + extension);
    }

    @Test
    void everyLookAndFacingHasAModelWhoseTexturesExist() throws IOException {
        JsonObject variants = read(ASSETS.resolve("blockstates/work_site_marker.json")).getAsJsonObject("variants");
        assertEquals(LOOKS.size() * FACINGS.size(), variants.size(), "the blockstate file lists a different number of variants");
        for (String look : LOOKS) {
            for (String facing : FACINGS) {
                String key = "facing=" + facing + ",look=" + look;
                assertTrue(variants.has(key), "no variant for " + key);
                String modelId = variants.getAsJsonObject(key).get("model").getAsString();
                assertEquals("dropzone:block/work_site_" + look, modelId, key + " does not show its own model");
                Path modelFile = assetPath("models", modelId, ".json");
                assertTrue(Files.exists(modelFile), modelId + " has no model file");
                for (Map.Entry<String, JsonElement> texture : read(modelFile).getAsJsonObject("textures").entrySet()) {
                    String textureId = texture.getValue().getAsString();
                    if (textureId.startsWith("dropzone:")) {
                        assertTrue(Files.exists(assetPath("textures", textureId, ".png")), textureId + " has no texture file");
                    }
                }
            }
        }
    }

    @Test
    void theItemShowsTheBlockAFreshlyPlacedMarkerShows() throws IOException {
        String parent = read(ASSETS.resolve("models/item/work_site_marker.json")).get("parent").getAsString();
        assertEquals("dropzone:block/work_site_" + LOOKS.get(0), parent, "the marker item does not show the look a new marker is placed with");
        assertTrue(Files.exists(assetPath("models", parent, ".json")), parent + " has no model file");
    }
}
