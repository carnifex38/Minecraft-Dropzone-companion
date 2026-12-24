package com.dorosz.dropzone.sparring;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import com.dorosz.dropzone.social.DialogueDetail;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShippedSparringLinesTest {
    private static final Path PERSONALITIES = Path.of("src/main/resources/data/dropzone/personality");
    private static final int FEWEST_LINES_A_POOL_MAY_HAVE = 3;

    private static List<Path> personalityFiles() throws IOException {
        try (Stream<Path> paths = Files.list(PERSONALITIES)) {
            return paths.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static JsonArray linesOf(Path file, String key) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonObject pools = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("dialogue_pools");
            assertTrue(pools.has(key), file.getFileName() + " has no pool " + key);
            JsonObject pool = pools.getAsJsonObject(key);
            assertTrue(pool.has("any"), file.getFileName() + " " + key + " must speak at every relationship tier");
            return pool.getAsJsonArray("any");
        }
    }

    private static int slots(String line) {
        return line.split("%s", -1).length - 1;
    }

    @Test
    void everyPersonalitySalutesYieldsToAndCheersANamedFighter() throws IOException {
        assertEquals(10, personalityFiles().size());
        for (Path file : personalityFiles()) {
            for (String key : List.of(SparringDialogue.SALUTE_KEY, SparringDialogue.YIELD_KEY, SparringDialogue.CHEER_KEY)) {
                JsonArray lines = linesOf(file, key);
                assertTrue(lines.size() >= FEWEST_LINES_A_POOL_MAY_HAVE, file.getFileName() + " " + key);
                for (JsonElement element : lines) {
                    String line = element.getAsString();
                    assertEquals(1, slots(line), file.getFileName() + " " + key + " names the opponent once: " + line);
                    assertEquals(1, line.chars().filter(character -> character == '%').count(), line);
                    assertTrue(DialogueDetail.format(line, key, "Luna").contains("Luna"), "the opponent's name keeps its capital in: " + line);
                }
            }
        }
    }

    @Test
    void everyPersonalityHasWinningLinesThatNeedNoName() throws IOException {
        for (Path file : personalityFiles()) {
            JsonArray lines = linesOf(file, SparringDialogue.WIN_KEY);
            assertTrue(lines.size() >= FEWEST_LINES_A_POOL_MAY_HAVE, file.getFileName().toString());
            for (JsonElement element : lines) {
                assertFalse(element.getAsString().contains("%"), file.getFileName() + " win line is spoken unformatted: " + element.getAsString());
            }
        }
    }
}
