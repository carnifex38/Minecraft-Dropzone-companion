package com.dorosz.dropzone.worksite;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.dorosz.dropzone.entity.WorkJob;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkSiteGuideTest {
    private static final String LANG_RESOURCE = "/assets/dropzone/lang/en_us.json";
    private static final String GUIDE_PREFIX = "dropzone.guide.worksite.";
    private static final String SITES_SECTION_KEY = "dropzone.guide.worksite.section.sites";
    private static final Pattern LANG_ENTRY = Pattern.compile("^\\s*\"([^\"]+)\"\\s*:\\s*\"(.*)\"\\s*,?\\s*$");
    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private static Map<String, String> englishLines() throws IOException {
        try (InputStream stream = WorkSiteGuideTest.class.getResourceAsStream(LANG_RESOURCE)) {
            assertNotNull(stream, LANG_RESOURCE + " must be on the test classpath");
            Map<String, String> lines = new LinkedHashMap<>();
            for (String line : new String(stream.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                Matcher entry = LANG_ENTRY.matcher(line);
                if (entry.matches()) {
                    lines.put(entry.group(1), entry.group(2));
                }
            }
            return lines;
        }
    }

    private static int placeholderCount(String line) {
        return line.split("%s", -1).length - 1;
    }

    @Test
    void everyKeyTheGuideShowsHasAnEnglishLine() throws IOException {
        Map<String, String> lines = englishLines();
        for (String key : WorkSiteGuide.translationKeys()) {
            assertTrue(lines.containsKey(key), key + " is shown by the guide but missing from en_us.json");
        }
    }

    @Test
    void noGuideLineInTheLangFileGoesUnused() throws IOException {
        for (String key : englishLines().keySet()) {
            if (key.startsWith(GUIDE_PREFIX)) {
                assertTrue(WorkSiteGuide.translationKeys().contains(key), key + " is in en_us.json but the guide never shows it");
            }
        }
    }

    @Test
    void everyStepLineTakesExactlyTheArgumentsTheGuideSuppliesIt() throws IOException {
        Map<String, String> lines = englishLines();
        for (WorkSiteGuide.Section section : WorkSiteGuide.sections()) {
            for (WorkSiteGuide.Step step : section.steps()) {
                String key = step.text().key();
                assertEquals(placeholderCount(lines.get(key)), step.text().arguments().size(), key + " placeholders against supplied arguments");
            }
        }
    }

    @Test
    void theOtherGuideLinesTakeNoArguments() throws IOException {
        Map<String, String> lines = englishLines();
        List<String> plainKeys = new ArrayList<>(List.of(WorkSiteGuide.TITLE_KEY, WorkSiteGuide.INTRO_KEY));
        for (WorkSiteGuide.Section section : WorkSiteGuide.sections()) {
            plainKeys.add(section.titleKey());
        }
        for (String key : plainKeys) {
            assertEquals(0, placeholderCount(lines.get(key)), key + " must not contain a placeholder");
        }
    }

    @Test
    void everyWorkJobHasItsSiteLineInTheSitesSection() {
        WorkSiteGuide.Section sites = WorkSiteGuide.sections().stream()
                .filter(section -> section.titleKey().equals(SITES_SECTION_KEY))
                .findFirst()
                .orElseThrow();
        for (WorkJob job : WorkJob.values()) {
            assertTrue(sites.steps().contains(WorkSiteGuide.siteStep(job)), job + " is missing from the guide's site list");
        }
    }

    @Test
    void everyIconIsANamespacedItemId() {
        for (WorkSiteGuide.Section section : WorkSiteGuide.sections()) {
            for (WorkSiteGuide.Step step : section.steps()) {
                assertTrue(ITEM_ID.matcher(step.iconItemId()).matches(), step.iconItemId() + " is not a namespaced id");
            }
        }
    }

    @Test
    void everySectionHasStepsAndNoKeyAppearsTwice() {
        List<String> everyKey = new ArrayList<>(List.of(WorkSiteGuide.TITLE_KEY, WorkSiteGuide.INTRO_KEY));
        assertFalse(WorkSiteGuide.sections().isEmpty());
        for (WorkSiteGuide.Section section : WorkSiteGuide.sections()) {
            assertFalse(section.steps().isEmpty(), section.titleKey() + " has no steps");
            everyKey.add(section.titleKey());
            for (WorkSiteGuide.Step step : section.steps()) {
                everyKey.add(step.text().key());
            }
        }
        assertEquals(everyKey.size(), WorkSiteGuide.translationKeys().size(), "a guide key is used twice");
    }
}
