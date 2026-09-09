package com.dorosz.dropzone.chat;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.social.NotableBiome;
import com.dorosz.dropzone.social.NotableStructure;

public enum ChatQuery {
    ORE(List.of("ore", "ores", "mineral", "minerals"), "ore", null, null),
    VILLAGE(List.of("village", "town"), "a village", NotableStructure.VILLAGE, null),
    STRONGHOLD(List.of("stronghold"), "a stronghold", NotableStructure.STRONGHOLD, null),
    TEMPLE(List.of("temple", "pyramid"), "a temple", NotableStructure.TEMPLE, null),
    FORTRESS(List.of("fortress"), "a fortress", NotableStructure.FORTRESS, null),
    MINESHAFT(List.of("mineshaft"), "a mineshaft", NotableStructure.MINESHAFT, null),
    ANCIENT_CITY(List.of("city", "ancient"), "an ancient city", NotableStructure.ANCIENT_CITY, null),
    OCEAN_MONUMENT(List.of("monument"), "an ocean monument", NotableStructure.OCEAN_MONUMENT, null),
    DESERT(List.of("desert"), "a desert", null, NotableBiome.DESERT),
    TAIGA(List.of("taiga", "snowy"), "a taiga", null, NotableBiome.TAIGA),
    JUNGLE(List.of("jungle"), "a jungle", null, NotableBiome.JUNGLE),
    MUSHROOM(List.of("mushroom"), "a mushroom island", null, NotableBiome.MUSHROOM),
    DEEP_DARK(List.of("deep"), "the deep dark", null, NotableBiome.DEEP_DARK);

    private static final List<String> LOCATE_KEYWORDS = List.of("nearest", "closest", "where");

    private final List<String> keywords;
    private final String phrase;
    private final NotableStructure structure;
    private final NotableBiome biome;

    ChatQuery(List<String> keywords, String phrase, NotableStructure structure, NotableBiome biome) {
        this.keywords = keywords;
        this.phrase = phrase;
        this.structure = structure;
        this.biome = biome;
    }

    public String phrase() {
        return this.phrase;
    }

    public Optional<NotableStructure> structure() {
        return Optional.ofNullable(this.structure);
    }

    public Optional<NotableBiome> biome() {
        return Optional.ofNullable(this.biome);
    }

    public static Optional<ChatQuery> match(List<String> words) {
        for (ChatQuery query : values()) {
            for (String word : words) {
                for (String keyword : query.keywords) {
                    if (FuzzyMatch.matches(word, keyword)) {
                        return Optional.of(query);
                    }
                }
            }
        }
        return Optional.empty();
    }

    public static boolean wantsNearestLookup(List<String> words) {
        for (String word : words) {
            for (String keyword : LOCATE_KEYWORDS) {
                if (FuzzyMatch.matches(word, keyword)) {
                    return true;
                }
            }
        }
        return false;
    }
}
