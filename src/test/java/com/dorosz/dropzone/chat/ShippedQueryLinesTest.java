package com.dorosz.dropzone.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class ShippedQueryLinesTest {
    private static final Path PERSONALITIES = Path.of("src/main/resources/data/dropzone/personality");
    private static final String LOCATE_FOUND = "chat.query.locate_found";
    private static final List<String> QUERY_POOLS = List.of(
            LOCATE_FOUND,
            "chat.query.locate_not_found",
            "chat.query.recall_found",
            "chat.query.recall_not_found"
    );
    private static final Pattern DOUBLED_ARTICLE = Pattern.compile(
            "\\b(no|any|a|an|the|one|another|some|each|every|this|that)\\s+(a|an|the)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static List<Path> personalityFiles() throws IOException {
        try (Stream<Path> paths = Files.list(PERSONALITIES)) {
            return paths.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static void forEveryQueryLine(QueryLineVisitor visitor) throws IOException {
        for (Path file : personalityFiles()) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject pools = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("dialogue_pools");
                for (String poolKey : QUERY_POOLS) {
                    for (Map.Entry<String, JsonElement> tier : pools.getAsJsonObject(poolKey).entrySet()) {
                        for (JsonElement line : tier.getValue().getAsJsonArray()) {
                            visitor.visit(file.getFileName() + " " + poolKey + " " + tier.getKey(), poolKey, tier.getKey(), line.getAsString());
                        }
                    }
                }
            }
        }
    }

    private static String detailFor(String poolKey, ChatQuery query) {
        String detail = LOCATE_FOUND.equals(poolKey) ? query.phrase() + " is about 120 blocks to the north" : query.phrase();
        return detail.toLowerCase(Locale.ROOT);
    }

    private static int slotCount(String line) {
        return line.split("%s", -1).length - 1;
    }

    @Test
    void everyShippedPersonalityIsPresent() throws IOException {
        assertEquals(10, personalityFiles().size());
    }

    @Test
    void noQueryLineDoublesAnArticleForAnyQueryPhrase() throws IOException {
        List<String> offenders = new ArrayList<>();
        forEveryQueryLine((where, poolKey, tier, line) -> {
            if (slotCount(line) != 1) {
                return;
            }
            for (ChatQuery query : ChatQuery.values()) {
                String spoken = line.formatted(detailFor(poolKey, query));
                if (DOUBLED_ARTICLE.matcher(spoken).find()) {
                    offenders.add(where + ": " + spoken);
                    return;
                }
            }
        });
        assertTrue(offenders.isEmpty(), offenders.size() + " lines double an article: " + offenders);
    }

    @Test
    void noQueryLineHasMoreThanOneSlotOrAnyOtherPercentSign() throws IOException {
        List<String> offenders = new ArrayList<>();
        forEveryQueryLine((where, poolKey, tier, line) -> {
            int slots = slotCount(line);
            int percents = line.length() - line.replace("%", "").length();
            if (slots > 1 || percents != slots) {
                offenders.add(where + ": " + line);
            }
        });
        assertTrue(offenders.isEmpty(), offenders.size() + " lines misuse a placeholder: " + offenders);
    }

    @Test
    void everyBondedQueryLineCarriesExactlyOneSlot() throws IOException {
        List<String> offenders = new ArrayList<>();
        forEveryQueryLine((where, poolKey, tier, line) -> {
            if ("bonded".equals(tier) && slotCount(line) != 1) {
                offenders.add(where + ": " + line);
            }
        });
        assertTrue(offenders.isEmpty(), offenders.size() + " bonded lines do not carry one slot: " + offenders);
    }

    @FunctionalInterface
    private interface QueryLineVisitor {
        void visit(String where, String poolKey, String tier, String line);
    }
}
