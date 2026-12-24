package com.dorosz.dropzone.client.gui;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class SparringGuide {
    static final String TITLE_KEY = "dropzone.guide.sparring.title";
    static final String INTRO_KEY = "dropzone.guide.sparring.intro";
    static final String ICON_ITEM_ID = "dropzone:sparring_bell";

    record Step(String iconItemId, String textKey) {}

    record Section(String titleKey, List<Step> steps) {}

    private static final String PREFIX = "dropzone.guide.sparring.";
    private static final String PAD_ICON = "dropzone:sparring_pad";

    private static final List<Section> SECTIONS = List.of(
            new Section(PREFIX + "section.build", List.of(
                    new Step(ICON_ITEM_ID, PREFIX + "build.bell"),
                    new Step(PAD_ICON, PREFIX + "build.pads"),
                    new Step("minecraft:orange_dye", PREFIX + "build.place"),
                    new Step("minecraft:compass", PREFIX + "build.arena")
            )),
            new Section(PREFIX + "section.match", List.of(
                    new Step("minecraft:player_head", PREFIX + "match.assign"),
                    new Step("minecraft:name_tag", PREFIX + "match.owners"),
                    new Step("minecraft:bell", PREFIX + "match.ring"),
                    new Step("minecraft:iron_sword", PREFIX + "match.fight")
            )),
            new Section(PREFIX + "section.rules", List.of(
                    new Step("minecraft:iron_helmet", PREFIX + "rules.size"),
                    new Step("minecraft:clock", PREFIX + "rules.match"),
                    new Step("minecraft:experience_bottle", PREFIX + "rules.talents"),
                    new Step("minecraft:golden_apple", PREFIX + "rules.restore"),
                    new Step("minecraft:spyglass", PREFIX + "rules.spectators")
            )),
            new Section(PREFIX + "section.around", List.of(
                    new Step("minecraft:spyglass", PREFIX + "around.spectators"),
                    new Step("minecraft:writable_book", PREFIX + "around.records"),
                    new Step("minecraft:red_bed", PREFIX + "around.own_bouts"),
                    new Step("minecraft:shield", PREFIX + "around.safety")
            ))
    );

    private SparringGuide() {}

    static List<Section> sections() {
        return SECTIONS;
    }

    static Set<String> translationKeys() {
        Set<String> keys = new LinkedHashSet<>(List.of(TITLE_KEY, INTRO_KEY));
        for (Section section : SECTIONS) {
            keys.add(section.titleKey());
            for (Step step : section.steps()) {
                keys.add(step.textKey());
            }
        }
        return keys;
    }
}
