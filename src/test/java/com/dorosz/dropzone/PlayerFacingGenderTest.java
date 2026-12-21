package com.dorosz.dropzone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class PlayerFacingGenderTest {
    private static final Path LANG = Path.of("src/main/resources/assets/dropzone/lang/en_us.json");
    private static final Path PERSONALITIES = Path.of("src/main/resources/data/dropzone/personality");
    private static final Pattern GENDERED_PRONOUN = Pattern.compile("\\b(she|her|hers|herself|he|him|his|himself)\\b", Pattern.CASE_INSENSITIVE);
    private static final int EXPECTED_PERSONALITIES = 10;
    private static final int MINIMUM_LANG_ENTRIES = 600;

    private static JsonObject read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static List<String> gendered(Map<String, String> texts) {
        List<String> offenders = new ArrayList<>();
        for (Map.Entry<String, String> entry : texts.entrySet()) {
            var matcher = GENDERED_PRONOUN.matcher(entry.getValue());
            if (matcher.find()) {
                offenders.add(entry.getKey() + " uses \"" + matcher.group() + "\": " + entry.getValue());
            }
        }
        return offenders;
    }

    @Test
    void noLangValueGivesAnyoneAGender() throws IOException {
        Map<String, String> texts = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : read(LANG).entrySet()) {
            texts.put(entry.getKey(), entry.getValue().getAsString());
        }

        assertTrue(texts.size() >= MINIMUM_LANG_ENTRIES, "the scan found only " + texts.size() + " lang entries, so the path is probably wrong");
        assertEquals(List.of(), gendered(texts), "player-facing text must say \"the companion\" or \"they\", never she, he or their forms");
    }

    @Test
    void noPersonalityBioGivesTheCompanionAGender() throws IOException {
        Map<String, String> bios = new java.util.LinkedHashMap<>();
        try (Stream<Path> files = Files.list(PERSONALITIES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                bios.put(file.getFileName().toString(), read(file).get("bio").getAsString());
            }
        }

        assertEquals(EXPECTED_PERSONALITIES, bios.size(), "every personality file should have a bio");
        assertEquals(List.of(), gendered(bios), "a personality is picked separately from the skin, so its bio must not gender the companion");
    }

    @Test
    void theCheckRecognisesTheWordsItIsMeantToCatch() {
        assertEquals(1, gendered(Map.of("a", "she'll tell you")).size(), "a contraction of she is caught");
        assertEquals(1, gendered(Map.of("a", "Praise HER work")).size(), "case does not matter");
        assertEquals(1, gendered(Map.of("a", "he herds")).size(), "he is caught");
        assertEquals(0, gendered(Map.of("a", "the shepherd herds them, then their sheep")).size(), "words that merely contain the letters are fine");
    }
}
