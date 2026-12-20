package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.GrowthJson;
import com.dorosz.dropzone.growth.data.GrowthRules;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.social.RelationshipTier;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

class GrowthJsonTest {
    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    private static boolean mentions(List<String> problems, String fragment) {
        return problems.stream().anyMatch(problem -> problem.contains(fragment));
    }

    private static final String VALID_PERK = """
            {"format": 1, "icon": "minecraft:golden_apple", "requires_mod": "irons_spellbooks",
             "effects": [
               {"type": "dropzone:damage_dealt", "bonus": 0.25, "when": {"self_health_below": 0.5}},
               {"type": "dropzone:damage_taken", "reduction": 0.15, "when": {"self_health_below": 0.5}}
             ]}
            """;

    @Test
    void rulesFallBackToTheDefaultsForMissingFields() {
        List<String> problems = new ArrayList<>();
        GrowthRules rules = GrowthJson.parseRules(json("{\"format\": 1, \"max_level\": 30}"), problems);
        assertEquals(List.of(), problems);
        assertEquals(30, rules.maxLevel());
        assertTrue(rules.enabled());
        assertEquals(GrowthRules.DEFAULT.orbShare(), rules.orbShare());
    }

    @Test
    void aNewerRulesFormatDisablesGrowth() {
        List<String> problems = new ArrayList<>();
        GrowthRules rules = GrowthJson.parseRules(json("{\"format\": 2, \"enabled\": true}"), problems);
        assertFalse(rules.enabled());
        assertTrue(mentions(problems, "newer than this mod supports"));
    }

    @Test
    void rulesWithoutAFormatOrWithOutOfRangeValuesDisableGrowth() {
        List<String> problems = new ArrayList<>();
        assertFalse(GrowthJson.parseRules(json("{\"enabled\": true}"), problems).enabled());
        assertFalse(GrowthJson.parseRules(json("{\"format\": 1, \"max_level\": 0}"), problems).enabled());
        assertFalse(GrowthJson.parseRules(json("{\"format\": 1, \"orb_share\": 1.5}"), problems).enabled());
        assertFalse(GrowthJson.parseRules(json("{\"format\": 1, \"max_damage_reduction\": 1.0}"), problems).enabled());
        assertFalse(GrowthJson.parseRules(json("[]"), problems).enabled());
        assertEquals(5, problems.size());
    }

    @Test
    void aValidPerkParsesWithItsEffectTypesAndModRequirement() {
        List<String> problems = new ArrayList<>();
        Optional<PerkDefinition> perk = GrowthJson.parsePerk("dropzone:bloodied", json(VALID_PERK), problems);
        assertEquals(List.of(), problems);
        assertTrue(perk.isPresent());
        assertEquals("minecraft:golden_apple", perk.get().icon());
        assertEquals(Optional.of("irons_spellbooks"), perk.get().requiresMod());
        assertEquals(List.of("damage_dealt", "damage_taken"), perk.get().effectTypes());
    }

    @Test
    void unknownKeysAreIgnored() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [], \"flavor\": \"anything\"}";
        Optional<PerkDefinition> perk = GrowthJson.parsePerk("dropzone:plain", json(text), problems);
        assertTrue(perk.isPresent());
        assertEquals(GrowthJson.DEFAULT_ICON, perk.get().icon());
        assertEquals(List.of(), problems);
    }

    @Test
    void aPerkWithAnUnknownEffectTypeIsSkippedAndNamed() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:damage_dealt\", \"bonus\": 1}, {\"type\": \"dropzone:teleport\"}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:odd", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "dropzone:odd"));
        assertTrue(mentions(problems, "effect 1"));
        assertTrue(mentions(problems, "unknown type"));
    }

    @Test
    void anEffectOutsideTheModNamespaceIsRejected() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [{\"type\": \"other:damage_dealt\"}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:odd", json(text), problems).isEmpty());
    }

    @Test
    void theAttackDamageAttributeIsNeverAllowed() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:attribute\", \"amount\": 2,"
                + " \"attribute\": \"minecraft:generic.attack_damage\", \"operation\": \"add_value\"}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:strong", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "attack damage"));
    }

    @Test
    void attributeEffectsNeedAnOperationAndAnAmount() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:attribute\", \"attribute\": \"minecraft:generic.armor\"}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:armor", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "operation"));
        assertTrue(mentions(problems, "amount"));
    }

    @Test
    void anUnknownConditionFailsTheWholePerk() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:damage_dealt\", \"bonus\": 0.1, \"when\": {\"at_night\": true}}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:night", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "unknown condition"));
    }

    @Test
    void numbersThatAreNotFiniteAreRejected() {
        List<String> problems = new ArrayList<>();
        String text = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:damage_dealt\", \"bonus\": 1e999}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:huge", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "not finite"));
    }

    @Test
    void ownerWindowsHoldNestedEffectsButNotAnotherWindow() {
        List<String> problems = new ArrayList<>();
        String valid = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:owner_hurt_window\", \"owner_below\": 0.5,"
                + " \"duration_ticks\": 160, \"cooldown_ticks\": 1200, \"effects\":"
                + " [{\"type\": \"dropzone:damage_dealt\", \"bonus\": 0.1}]}]}";
        Optional<PerkDefinition> perk = GrowthJson.parsePerk("dropzone:rally", json(valid), problems);
        assertEquals(List.of(), problems);
        assertEquals(List.of("owner_hurt_window"), perk.orElseThrow().effectTypes());

        String nested = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:owner_hurt_window\", \"owner_below\": 0.5,"
                + " \"duration_ticks\": 160, \"cooldown_ticks\": 1200, \"effects\":"
                + " [{\"type\": \"dropzone:owner_hurt_window\", \"effects\": []}]}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:deep", json(nested), problems).isEmpty());
        assertTrue(mentions(problems, "window inside a window"));

        String empty = "{\"format\": 1, \"effects\": [{\"type\": \"dropzone:owner_hurt_window\"}]}";
        assertTrue(GrowthJson.parsePerk("dropzone:empty", json(empty), new ArrayList<>()).isEmpty());
    }

    @Test
    void perksNeedAFormatAnEffectsArrayAndAnIconThatIsAnId() {
        assertTrue(GrowthJson.parsePerk("dropzone:a", json("{\"effects\": []}"), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parsePerk("dropzone:a", json("{\"format\": 2, \"effects\": []}"), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parsePerk("dropzone:a", json("{\"format\": 1}"), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parsePerk("dropzone:a", json("{\"format\": 1, \"icon\": \"Not An Id\", \"effects\": []}"), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parsePerk("dropzone:a", json("[]"), new ArrayList<>()).isEmpty());
    }

    private static final String VALID_TREE = """
            {"format": 1, "tracks": [
              {"id": "combat", "meter": "combat_level", "tiers": [
                {"unlock": 5, "slots": [{"lane": "all", "options": [{"perk": "a:one"}, {"perk": "a:two"}]}]}
              ]},
              {"id": "heart", "meter": "bond", "tiers": [
                {"unlock": "friend", "slots": [{"lane": "all", "options": [{"perk": "a:three"}, {"perk": "a:four"}]}]},
                {"unlock": "BONDED", "secret": true, "slots": [{"lane": "all", "group": "vow", "options": [
                  {"perk": "a:five", "offer": {"item_tag": "a:ring", "riddle": "a.riddle"}}, {"perk": "a:six"}]}]}
              ]}
            ]}
            """;

    @Test
    void aValidTreeParsesWithLevelAndTierUnlocksOffersAndGroups() {
        List<String> problems = new ArrayList<>();
        Optional<TreeDefinition> tree = GrowthJson.parseTree("dropzone:default", json(VALID_TREE), problems);
        assertEquals(List.of(), problems);
        TreeDefinition parsed = tree.orElseThrow();
        assertEquals(2, parsed.tracks().size());
        TreeDefinition.Track heart = parsed.track("heart").orElseThrow();
        assertEquals(GrowthMeter.BOND, heart.meter());
        assertEquals(Optional.of(RelationshipTier.FRIEND), heart.tiers().get(0).unlock().tier());
        assertEquals(Optional.of(RelationshipTier.BONDED), heart.tiers().get(1).unlock().tier());
        assertTrue(heart.tiers().get(1).secret());
        TreeDefinition.Slot vow = heart.tiers().get(1).slots().get(0);
        assertEquals(Optional.of("vow"), vow.group());
        assertEquals(Optional.of(new TreeDefinition.Offer("a:ring", "a.riddle")), vow.options().get(0).offer());
        assertEquals(Optional.empty(), vow.options().get(1).offer());
        assertEquals(5, parsed.track("combat").orElseThrow().tiers().get(0).unlock().level());
    }

    @Test
    void aTreeWithAnUnknownLaneIsRejected() {
        List<String> problems = new ArrayList<>();
        String text = VALID_TREE.replace("\"lane\": \"all\", \"options\": [{\"perk\": \"a:one\"}", "\"lane\": \"hunt\", \"options\": [{\"perk\": \"a:one\"}");
        assertTrue(GrowthJson.parseTree("dropzone:bad", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "lane"));
    }

    @Test
    void aTreeBrokenByTheValidatorIsRejectedWithItsId() {
        List<String> problems = new ArrayList<>();
        String text = VALID_TREE.replace("{\"perk\": \"a:two\"}", "{\"perk\": \"a:one\"}");
        assertTrue(GrowthJson.parseTree("dropzone:dupe", json(text), problems).isEmpty());
        assertTrue(mentions(problems, "tree dropzone:dupe"));
        assertTrue(mentions(problems, "a:one"));
    }

    @Test
    void unreadableUnlocksAndOptionsAreRejected() {
        assertTrue(GrowthJson.parseTree("dropzone:a", json(VALID_TREE.replace("\"friend\"", "\"nobody\"")), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parseTree("dropzone:a", json(VALID_TREE.replace("\"unlock\": 5", "\"unlock\": 5.5")), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parseTree("dropzone:a", json(VALID_TREE.replace("\"item_tag\": \"a:ring\", ", "")), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parseTree("dropzone:a", json(VALID_TREE.replace("\"meter\": \"bond\"", "\"meter\": \"mood\"")), new ArrayList<>()).isEmpty());
        assertTrue(GrowthJson.parseTree("dropzone:a", json("{\"tracks\": []}"), new ArrayList<>()).isEmpty());
    }
}
