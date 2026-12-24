package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.state.PicksWaiting;
import com.dorosz.dropzone.growth.view.GrowthTreeView;
import com.dorosz.dropzone.growth.view.PerkText;
import com.dorosz.dropzone.social.RelationshipTier;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

class ShippedPerkTextTest {
    private static final Path LANG = Path.of("src/main/resources/assets/dropzone/lang/en_us.json");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?s");

    private static Map<String, String> lang() throws IOException {
        try (Reader reader = Files.newBufferedReader(LANG)) {
            return new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType());
        }
    }

    private static int placeholdersNeeded(String text) {
        Matcher matcher = PLACEHOLDER.matcher(text.replace("%%", ""));
        int sequential = 0;
        int highest = 0;
        while (matcher.find()) {
            if (matcher.group(1) == null) {
                sequential++;
                highest = Math.max(highest, sequential);
            } else {
                highest = Math.max(highest, Integer.parseInt(matcher.group(1)));
            }
        }
        return highest;
    }

    @Test
    void everyShippedPerkHasANameADescriptionAndASuitsLine() throws IOException {
        Map<String, String> lang = lang();
        for (PerkDefinition perk : ShippedGrowthData.definitions().perks().values()) {
            for (String key : List.of(PerkText.nameKey(perk.id()), PerkText.descriptionKey(perk.id()), PerkText.suitsKey(perk.id()))) {
                assertTrue(lang.containsKey(key), "missing lang key " + key);
                assertFalse(lang.get(key).isBlank(), "blank lang key " + key);
            }
        }
    }

    @Test
    void everyDescriptionPlaceholderHasAValueFromTheTuning() throws IOException {
        Map<String, String> lang = lang();
        for (PerkDefinition perk : ShippedGrowthData.definitions().perks().values()) {
            String description = lang.get(PerkText.descriptionKey(perk.id()));
            int needed = placeholdersNeeded(description);
            List<String> values = perk.displayValues();
            assertTrue(needed >= 1, perk.id() + " describes nothing the tuning could change");
            assertTrue(needed <= values.size(), perk.id() + " wants " + needed + " values but the effects give " + values);
        }
    }

    @Test
    void everyTreePerkIsAShippedPerk() {
        GrowthDefinitions definitions = ShippedGrowthData.definitions();
        for (TreeDefinition tree : definitions.trees().values()) {
            for (String perkId : tree.perkIds()) {
                assertTrue(definitions.perks().containsKey(perkId), perkId);
            }
        }
    }

    @Test
    void displayValuesFollowTheTuningNumbers() {
        Map<String, PerkDefinition> perks = ShippedGrowthData.definitions().perks();
        assertEquals(List.of("10"), perks.get("dropzone:fierce").displayValues());
        assertEquals(List.of("2"), perks.get("dropzone:tough").displayValues());
        assertEquals(List.of("60"), perks.get("dropzone:steady_footing").displayValues());
        assertEquals(List.of("30"), perks.get("dropzone:swift_arrows").displayValues());
        assertEquals(List.of("0.75"), perks.get("dropzone:quick_draw").displayValues());
        assertEquals(List.of("25", "40"), perks.get("dropzone:giant_slayer").displayValues());
        assertEquals(List.of("4", "10"), perks.get("dropzone:sturdy_bond").displayValues());
        assertEquals(List.of("10", "10"), perks.get("dropzone:eager").displayValues());
        assertEquals(List.of("15", "3", "6", "5"), perks.get("dropzone:momentum").displayValues());
        assertEquals(List.of("50", "8", "60", "30", "15"), perks.get("dropzone:rally").displayValues());
        assertEquals(List.of("0.6", "25", "50", "0.6", "25", "50"), perks.get("dropzone:ascendant").displayValues());
        assertEquals(List.of("15"), perks.get("dropzone:arcane_efficiency").displayValues());
    }

    @Test
    void numbersDropTrailingZerosAndKeepRealFractions() {
        assertEquals("10", EffectDisplay.number(10.0D));
        assertEquals("0.6", EffectDisplay.number(0.6D));
        assertEquals("2.5", EffectDisplay.number(2.5D));
        assertEquals("30", EffectDisplay.percent(1.3D - 1.0D));
        assertEquals("0.25", EffectDisplay.number(0.25D));
        assertEquals("0.05", EffectDisplay.number(0.05D));
    }

    @Test
    void theViewCountsEveryWaitingPickTheSameWayTheServerDoes() {
        GrowthDefinitions definitions = ShippedGrowthData.definitions();
        TreeDefinition tree = definitions.defaultTree().orElseThrow();
        int maxLevel = definitions.rules().maxLevel();
        for (int level = 0; level <= maxLevel; level++) {
            for (RelationshipTier bond : RelationshipTier.values()) {
                for (int picked = 0; picked <= 2; picked++) {
                    CompanionGrowth growth = new CompanionGrowth();
                    if (picked >= 1) {
                        growth.recordPick("combat", 0, "dropzone:fierce");
                    }
                    if (picked >= 2) {
                        growth.recordPick("heart", 0, "dropzone:eager");
                    }
                    GrowthTreeView view = GrowthTreeView.build(
                            true, tree, growth,
                            new GrowthPicks.Standing(level, bond, java.util.EnumSet.allOf(com.dorosz.dropzone.growth.GrowthLane.class)),
                            definitions::isPerkUsable);
                    assertEquals(PicksWaiting.count(tree, growth, level, bond), view.picksWaiting(), "level " + level + " bond " + bond + " picked " + picked);
                }
            }
        }
        assertTrue(GrowthLevels.maxXp(maxLevel) > 0);
    }
}
