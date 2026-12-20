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

class ShippedSentenceStartTest {
    private static final Path PERSONALITIES = Path.of("src/main/resources/data/dropzone/personality");
    private static final Pattern SLOT_STARTS_A_SENTENCE = Pattern.compile("^%s|(?<!\\.)[.!?][\"']?\\s+%s");
    private static final Pattern LOWERCASE_DETAIL_STARTS_A_SENTENCE = Pattern.compile("^iron ore|(?<!\\.)[.!?][\"']?\\s+iron ore");

    private static List<Path> personalityFiles() throws IOException {
        try (Stream<Path> paths = Files.list(PERSONALITIES)) {
            return paths.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    @Test
    void noShippedLineSpeaksALowercaseDetailAtTheStartOfASentence() throws IOException {
        assertEquals(10, personalityFiles().size());
        List<String> offenders = new ArrayList<>();
        int sentenceStarts = 0;
        for (Path file : personalityFiles()) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject pools = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("dialogue_pools");
                for (Map.Entry<String, JsonElement> pool : pools.entrySet()) {
                    for (Map.Entry<String, JsonElement> tier : pool.getValue().getAsJsonObject().entrySet()) {
                        for (JsonElement element : tier.getValue().getAsJsonArray()) {
                            String line = element.getAsString();
                            if (!line.contains("%s")) {
                                continue;
                            }
                            if (SLOT_STARTS_A_SENTENCE.matcher(line).find()) {
                                sentenceStarts++;
                            }
                            String spoken = DialogueDetail.format(line, pool.getKey(), "Iron Ore");
                            if (LOWERCASE_DETAIL_STARTS_A_SENTENCE.matcher(spoken).find()) {
                                offenders.add(file.getFileName() + " " + pool.getKey() + " " + tier.getKey() + ": " + spoken);
                            }
                        }
                    }
                }
            }
        }
        assertTrue(sentenceStarts > 60, "only " + sentenceStarts + " shipped lines start a sentence with their slot, so this guard checks almost nothing");
        assertTrue(offenders.isEmpty(), offenders.size() + " lines start a sentence with a lowercase detail: " + offenders);
    }
}
