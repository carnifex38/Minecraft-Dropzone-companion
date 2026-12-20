package com.dorosz.dropzone.social;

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

class ShippedArticleLinesTest {
    private static final Path PERSONALITIES = Path.of("src/main/resources/data/dropzone/personality");
    private static final Pattern ARTICLE_BEFORE_SLOT = Pattern.compile("\\b[Aa]n?\\s+%s");
    private static final Pattern WRONG_AN = Pattern.compile("\\b[Aa]n\\s+(zombie|skeleton|creeper|spider)\\b");
    private static final Pattern WRONG_A = Pattern.compile("\\b[Aa]\\s+(enderman|evoker|iron golem|elder guardian|axolotl)\\b");

    private static List<Path> personalityFiles() throws IOException {
        try (Stream<Path> paths = Files.list(PERSONALITIES)) {
            return paths.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    @Test
    void everyShippedLineWithAnArticleBeforeItsSlotAgreesWithAnyMobName() throws IOException {
        assertEquals(10, personalityFiles().size());
        List<String> offenders = new ArrayList<>();
        int checked = 0;
        for (Path file : personalityFiles()) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject pools = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("dialogue_pools");
                for (Map.Entry<String, JsonElement> pool : pools.entrySet()) {
                    for (Map.Entry<String, JsonElement> tier : pool.getValue().getAsJsonObject().entrySet()) {
                        for (JsonElement element : tier.getValue().getAsJsonArray()) {
                            String line = element.getAsString();
                            if (!ARTICLE_BEFORE_SLOT.matcher(line).find()) {
                                continue;
                            }
                            checked++;
                            String vowel = DialogueDetail.format(line, pool.getKey(), "Enderman");
                            String consonant = DialogueDetail.format(line, pool.getKey(), "Zombie");
                            if (WRONG_A.matcher(vowel).find() || WRONG_AN.matcher(consonant).find()) {
                                offenders.add(file.getFileName() + " " + pool.getKey() + " " + tier.getKey() + ": " + vowel + " / " + consonant);
                            }
                        }
                    }
                }
            }
        }
        assertTrue(checked > 0, "no shipped line puts an article before its slot any more, so this guard checks nothing");
        assertTrue(offenders.isEmpty(), offenders.size() + " lines keep the wrong article: " + offenders);
    }
}
