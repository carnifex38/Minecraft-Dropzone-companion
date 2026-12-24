package com.dorosz.dropzone.client.gui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.DodgeStyle;
import com.dorosz.dropzone.entity.CompanionPassive;
import com.dorosz.dropzone.entity.GuardStyle;
import com.dorosz.dropzone.entity.LowHealthResponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BehaviorHintsTest {
    private static final String LANG_RESOURCE = "/assets/dropzone/lang/en_us.json";
    private static final Pattern LANG_ENTRY = Pattern.compile("^\\s*\"([^\"]+)\"\\s*:\\s*\"(.*)\"\\s*,?\\s*$");
    private static final Pattern PRONOUN = Pattern.compile("\\b(he|she|his|her|hers|him|himself|herself)\\b", Pattern.CASE_INSENSITIVE);

    private static Map<String, String> englishLines() throws IOException {
        try (InputStream stream = BehaviorHintsTest.class.getResourceAsStream(LANG_RESOURCE)) {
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

    private static int placeholders(String line) {
        return line.split("%s", -1).length - 1;
    }

    private static void assertLine(Map<String, String> lines, String key, int expectedPlaceholders) {
        assertTrue(lines.containsKey(key), key + " is missing from en_us.json");
        assertEquals(expectedPlaceholders, placeholders(lines.get(key)), key + " placeholders");
        assertFalse(PRONOUN.matcher(lines.get(key)).find(), key + " names the companion with a pronoun: " + lines.get(key));
    }

    @Test
    void everyChoiceHasAHintLine() throws IOException {
        Map<String, String> lines = englishLines();
        for (CompanionMode mode : CompanionMode.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.MODE, mode), 0);
        }
        for (CombatStance stance : CombatStance.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.STANCE, stance), 0);
        }
        for (LowHealthResponse response : LowHealthResponse.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.LOW_HEALTH, response), 0);
        }
        for (CombatProfile profile : CombatProfile.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.PROFILE, profile), 0);
        }
        for (DodgeStyle style : DodgeStyle.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.DODGE, style), 0);
            assertLine(lines, "dropzone.dodge." + style.name().toLowerCase(Locale.ROOT), 0);
        }
        for (GuardStyle style : GuardStyle.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.GUARD, style), 0);
            assertLine(lines, "dropzone.guard." + style.name().toLowerCase(Locale.ROOT), 0);
        }
        for (CompanionPassive passive : CompanionPassive.values()) {
            assertLine(lines, BehaviorHints.optionKey(BehaviorHints.PASSIVE, passive), 0);
            assertLine(lines, BehaviorHints.nameKey(BehaviorHints.PASSIVE, passive), 0);
        }
    }

    @Test
    void theHomeChoiceExplainsWhatItNeedsWhenNoHomeIsSet() throws IOException {
        assertLine(englishLines(), BehaviorHints.HOME_NEEDS_A_HOME_KEY, 0);
    }

    @Test
    void everyOtherSettingHasAHintLine() throws IOException {
        Map<String, String> lines = englishLines();
        for (BehaviorHints.Setting setting : BehaviorHints.Setting.values()) {
            assertLine(lines, setting.key(), 0);
        }
    }

    @Test
    void theAlliesAndEnemiesScreenLabelsEverySwitchItHolds() throws IOException {
        Map<String, String> lines = englishLines();
        assertLine(lines, "dropzone.screen.relations.friendly_fire", 0);
        assertLine(lines, "dropzone.screen.relations.retaliate_against_players", 0);
        assertLine(lines, "dropzone.screen.relations.assist_strangers", 0);
    }

    @Test
    void theAlliesAndEnemiesHintNamesTheStrangersSwitchSinceItLivesThere() throws IOException {
        String hint = englishLines().get(BehaviorHints.Setting.ALLIES_AND_ENEMIES.key());
        assertTrue(hint.toLowerCase(Locale.ROOT).contains("strangers"), hint);
    }

    @Test
    void everyOverviewPieceExistsAndTakesTheCompanionNameWhereItShould() throws IOException {
        Map<String, String> lines = englishLines();
        for (CompanionMode mode : CompanionMode.values()) {
            assertLine(lines, BehaviorHints.nounKey(mode), 0);
            assertLine(lines, BehaviorHints.overviewModeKey(mode), 1);
        }
        for (CombatStance stance : CombatStance.values()) {
            assertLine(lines, BehaviorHints.overviewStanceKey(stance), 0);
        }
        for (LowHealthResponse response : LowHealthResponse.values()) {
            assertLine(lines, BehaviorHints.overviewLowHealthKey(response), 1);
        }
        assertLine(lines, "dropzone.screen.behavior.overview.text", 3);
        assertLine(lines, "dropzone.screen.behavior.overview.text_short", 2);
        assertLine(lines, "dropzone.screen.behavior.overview_title", 2);
        assertLine(lines, "dropzone.screen.behavior.hint_title", 1);
        assertLine(lines, "dropzone.screen.behavior.chip", 2);
    }

    @Test
    void everySectionHasATitleAndSubtitle() throws IOException {
        Map<String, String> lines = englishLines();
        assertLine(lines, "dropzone.screen.behavior.section.mode", 0);
        assertLine(lines, "dropzone.screen.behavior.section.mode.subtitle", 0);
        assertLine(lines, "dropzone.screen.behavior.section.stance", 0);
        assertLine(lines, "dropzone.screen.behavior.section.stance.subtitle", 0);
        assertLine(lines, "dropzone.screen.behavior.section.low_health", 0);
        assertLine(lines, "dropzone.screen.behavior.section.low_health.subtitle", 0);
        assertLine(lines, "dropzone.screen.behavior.section.profile", 0);
        assertLine(lines, "dropzone.screen.behavior.section.profile.subtitle", 0);
        assertLine(lines, "dropzone.screen.behavior.section.dodge", 0);
        assertLine(lines, "dropzone.screen.behavior.section.dodge.subtitle", 0);
        assertLine(lines, "dropzone.screen.behavior.dodge_label", 0);
        assertLine(lines, "dropzone.screen.behavior.section.guard", 0);
        assertLine(lines, "dropzone.screen.behavior.section.guard.subtitle", 0);
        assertLine(lines, "dropzone.screen.behavior.guard_label", 0);
        assertLine(lines, "dropzone.screen.behavior.other_settings", 0);
    }

    @Test
    void everyHintLineFitsTheHintPanelWithoutBeingCutShort() throws IOException {
        Map<String, String> lines = englishLines();
        for (Map.Entry<String, String> line : lines.entrySet()) {
            if (line.getKey().startsWith("dropzone.hint.")) {
                assertTrue(line.getValue().length() <= 150, line.getKey() + " is " + line.getValue().length() + " characters");
            }
        }
    }
}
