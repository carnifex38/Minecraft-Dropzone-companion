package com.dorosz.dropzone.client.gui;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringGuideTest {
    private static final Path LANG = Path.of("src/main/resources/assets/dropzone/lang/en_us.json");
    private static final String GUIDE_PREFIX = "dropzone.guide.sparring.";

    private static JsonObject lang;

    @BeforeAll
    static void readLang() throws IOException {
        try (Reader reader = Files.newBufferedReader(LANG)) {
            lang = JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test
    void everyGuideStringExistsAndTakesNoValues() {
        for (String key : SparringGuide.translationKeys()) {
            assertTrue(lang.has(key), key + " is missing from the lang file");
            String text = lang.get(key).getAsString();
            assertFalse(text.isBlank(), key + " is blank");
            assertFalse(text.contains("%"), key + " must not hold a placeholder, the page fills none in");
        }
    }

    @Test
    void theLangFileHoldsNoGuideLineThePageDoesNotShow() {
        Set<String> shown = SparringGuide.translationKeys();
        Set<String> written = new HashSet<>();
        for (String key : lang.keySet()) {
            if (key.startsWith(GUIDE_PREFIX)) {
                written.add(key);
            }
        }
        assertEquals(shown, written);
    }

    @Test
    void everySectionHasStepsAndEveryStepAnIcon() {
        assertEquals(4, SparringGuide.sections().size());
        for (SparringGuide.Section section : SparringGuide.sections()) {
            assertFalse(section.steps().isEmpty(), section.titleKey() + " has no steps");
            for (SparringGuide.Step step : section.steps()) {
                assertTrue(step.iconItemId().contains(":"), step.textKey() + " needs a full item id");
            }
        }
    }
}
