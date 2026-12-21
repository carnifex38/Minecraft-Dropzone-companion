package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import com.dorosz.dropzone.client.ModKeyNames;

final class ControlsGuide {
    static final String TITLE_KEY = "dropzone.guide.controls.title";
    static final String INTRO_KEY = "dropzone.guide.controls.intro";

    enum Appearance { SHOWN, UNBOUND, HIDDEN }

    record Step(String iconItemId, String textKey, String unboundTextKey, List<String> shownBindings, List<String> alsoRequiredBindings) {
        Appearance appearance(Predicate<String> isBound) {
            boolean everyKeyBound = this.shownBindings.stream().allMatch(isBound) && this.alsoRequiredBindings.stream().allMatch(isBound);
            if (everyKeyBound) {
                return Appearance.SHOWN;
            }
            return this.unboundTextKey == null ? Appearance.HIDDEN : Appearance.UNBOUND;
        }

        List<String> allBindings() {
            List<String> all = new ArrayList<>(this.shownBindings);
            all.addAll(this.alsoRequiredBindings);
            return all;
        }
    }

    record Section(String titleKey, List<Step> steps) {}

    private static final String WORK_SITE_MARKER_ICON = "dropzone:work_site_marker";
    private static final String WHEEL_PREFIX = "dropzone.guide.controls.keys.wheel";
    private static final List<String> FIRST_FOUR_HOTBAR_BINDINGS = List.of("key.hotbar.1", "key.hotbar.2", "key.hotbar.3", "key.hotbar.4");

    private static final List<Section> SECTIONS = List.of(
            new Section("dropzone.guide.controls.section.keys", List.of(
                    keyed("minecraft:player_head", "dropzone.guide.controls.keys.window", ModKeyNames.COMPANION_LIST),
                    keyed("minecraft:goat_horn", WHEEL_PREFIX, ModKeyNames.PARTY_WHEEL),
                    new Step("minecraft:clock", WHEEL_PREFIX + "_tap", null, List.of(ModKeyNames.PARTY_WHEEL), List.of()),
                    new Step("minecraft:name_tag", WHEEL_PREFIX + "_who", null, FIRST_FOUR_HOTBAR_BINDINGS, List.of(ModKeyNames.PARTY_WHEEL))
            )),
            new Section("dropzone.guide.controls.section.other", List.of(
                    plain("minecraft:compass", "dropzone.guide.controls.other.companion"),
                    plain(WORK_SITE_MARKER_ICON, "dropzone.guide.controls.other.marker"),
                    plain("minecraft:shield", "dropzone.guide.controls.other.allies"),
                    plain("minecraft:painting", "dropzone.guide.controls.other.display")
            ))
    );

    private ControlsGuide() {}

    static List<Section> sections() {
        return SECTIONS;
    }

    static Set<String> translationKeys() {
        Set<String> keys = new LinkedHashSet<>(List.of(TITLE_KEY, INTRO_KEY));
        for (Section section : SECTIONS) {
            keys.add(section.titleKey());
            for (Step step : section.steps()) {
                keys.add(step.textKey());
                if (step.unboundTextKey() != null) {
                    keys.add(step.unboundTextKey());
                }
            }
        }
        return keys;
    }

    private static Step keyed(String iconItemId, String textKey, String binding) {
        return new Step(iconItemId, textKey, textKey + "_unbound", List.of(binding), List.of());
    }

    private static Step plain(String iconItemId, String textKey) {
        return new Step(iconItemId, textKey, null, List.of(), List.of());
    }
}
