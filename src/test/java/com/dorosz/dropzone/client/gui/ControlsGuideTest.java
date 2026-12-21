package com.dorosz.dropzone.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.client.ModKeyNames;
import com.dorosz.dropzone.client.gui.ControlsGuide.Appearance;
import com.dorosz.dropzone.client.gui.ControlsGuide.Section;
import com.dorosz.dropzone.client.gui.ControlsGuide.Step;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class ControlsGuideTest {
    private static final Path LANG = Path.of("src/main/resources/assets/dropzone/lang/en_us.json");
    private static final Pattern PLACEHOLDER = Pattern.compile("%s");
    private static final Pattern TYPED_KEY = Pattern.compile("\\b(press|hold|tap)\\s+(the\\s+)?([A-Z0-9]|grave|backtick)\\b|`", Pattern.CASE_INSENSITIVE);
    private static final Set<String> KNOWN_BINDINGS = Set.of(
            ModKeyNames.COMPANION_LIST, ModKeyNames.PARTY_WHEEL, "key.hotbar.1", "key.hotbar.2", "key.hotbar.3", "key.hotbar.4");

    private static JsonObject lang;

    @BeforeAll
    static void readLang() throws IOException {
        try (Reader reader = Files.newBufferedReader(LANG)) {
            lang = JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static String text(String key) {
        assertTrue(lang.has(key), key + " is missing from the lang file");
        return lang.get(key).getAsString();
    }

    private static int placeholders(String text) {
        return (int) PLACEHOLDER.matcher(text).results().count();
    }

    private static Step step(String textKey) {
        return ControlsGuide.sections().stream().flatMap(section -> section.steps().stream())
                .filter(step -> step.textKey().equals(textKey)).findFirst().orElseThrow();
    }

    @Test
    void everyGuideStringExistsInTheLangFile() {
        for (String key : ControlsGuide.translationKeys()) {
            assertFalse(text(key).isBlank(), key + " is blank");
        }
    }

    @Test
    void eachKeyedLineHasOnePlaceholderPerShownKeyAndTheUnboundLineHasNone() {
        for (Section section : ControlsGuide.sections()) {
            for (Step step : section.steps()) {
                assertEquals(step.shownBindings().size(), placeholders(text(step.textKey())), step.textKey() + " needs one %s per shown key");
                if (step.unboundTextKey() != null) {
                    assertEquals(0, placeholders(text(step.unboundTextKey())), step.unboundTextKey() + " must not have a %s");
                }
            }
        }
    }

    @Test
    void onlyRealBindingsAreNamedAndTheModsOwnKeysAreTranslated() {
        for (Section section : ControlsGuide.sections()) {
            for (Step step : section.steps()) {
                assertTrue(KNOWN_BINDINGS.containsAll(step.allBindings()), step.textKey() + " names a binding that is not registered: " + step.allBindings());
            }
        }
        assertTrue(lang.has(ModKeyNames.COMPANION_LIST), "the Companions window key needs a Controls label");
        assertTrue(lang.has(ModKeyNames.PARTY_WHEEL), "the wheel key needs a Controls label");
        assertEquals("key.dropzone.companion_list", ModKeyNames.COMPANION_LIST);
        assertEquals("key.dropzone.party_wheel", ModKeyNames.PARTY_WHEEL);
    }

    @Test
    void noGuideTextTypesAKeyName() {
        for (String key : ControlsGuide.translationKeys()) {
            assertFalse(TYPED_KEY.matcher(text(key)).find(), key + " types a key name instead of taking it from the keybind: " + text(key));
        }
    }

    @Test
    void everyIconIsANamespacedItemId() {
        for (Section section : ControlsGuide.sections()) {
            for (Step step : section.steps()) {
                assertNotNull(step.iconItemId());
                assertTrue(step.iconItemId().matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), step.iconItemId());
            }
        }
    }

    @Test
    void everyKeyBoundShowsEveryLine() {
        Predicate<String> allBound = name -> true;
        for (Section section : ControlsGuide.sections()) {
            for (Step step : section.steps()) {
                assertEquals(Appearance.SHOWN, step.appearance(allBound), step.textKey());
            }
        }
    }

    @Test
    void anUnboundWheelKeySwitchesItsLineAndHidesTheLinesThatNeedIt() {
        Predicate<String> wheelUnbound = name -> !name.equals(ModKeyNames.PARTY_WHEEL);

        assertEquals(Appearance.UNBOUND, step("dropzone.guide.controls.keys.wheel").appearance(wheelUnbound));
        assertEquals(Appearance.HIDDEN, step("dropzone.guide.controls.keys.wheel_tap").appearance(wheelUnbound));
        assertEquals(Appearance.HIDDEN, step("dropzone.guide.controls.keys.wheel_who").appearance(wheelUnbound));
        assertEquals(Appearance.SHOWN, step("dropzone.guide.controls.keys.window").appearance(wheelUnbound));
    }

    @Test
    void anUnboundCompanionListKeySwitchesOnlyItsOwnLine() {
        Predicate<String> windowUnbound = name -> !name.equals(ModKeyNames.COMPANION_LIST);

        assertEquals(Appearance.UNBOUND, step("dropzone.guide.controls.keys.window").appearance(windowUnbound));
        assertEquals(Appearance.SHOWN, step("dropzone.guide.controls.keys.wheel").appearance(windowUnbound));
        assertEquals(Appearance.SHOWN, step("dropzone.guide.controls.keys.wheel_who").appearance(windowUnbound));
    }

    @Test
    void anUnboundHotbarKeyHidesTheWhoLineButNotTheWheelLine() {
        Predicate<String> hotbarTwoUnbound = name -> !name.equals("key.hotbar.2");

        assertEquals(Appearance.HIDDEN, step("dropzone.guide.controls.keys.wheel_who").appearance(hotbarTwoUnbound));
        assertEquals(Appearance.SHOWN, step("dropzone.guide.controls.keys.wheel").appearance(hotbarTwoUnbound));
    }

    @Test
    void theWhoLineShowsAllFourHotbarKeysInOrder() {
        assertEquals(List.of("key.hotbar.1", "key.hotbar.2", "key.hotbar.3", "key.hotbar.4"), step("dropzone.guide.controls.keys.wheel_who").shownBindings());
    }

    @Test
    void menusWithoutAKeyNeverDependOnOne() {
        Section other = ControlsGuide.sections().get(1);

        assertFalse(other.steps().isEmpty());
        for (Step step : other.steps()) {
            assertTrue(step.allBindings().isEmpty(), step.textKey());
            assertEquals(Appearance.SHOWN, step.appearance(name -> false), step.textKey());
        }
    }
}
