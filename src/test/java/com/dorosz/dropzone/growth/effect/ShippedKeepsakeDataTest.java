package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.view.PerkText;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

class ShippedKeepsakeDataTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path LANG = RESOURCES.resolve("assets/dropzone/lang/en_us.json");
    private static final Path PERSONALITIES = RESOURCES.resolve("data/dropzone/personality");
    private static final List<String> VOW_POOLS = List.of(
            PerkText.vowBarkKey("dropzone:spouse"),
            PerkText.vowBarkKey("dropzone:sworn_friend"),
            "banter.topic.recap_vow.open"
    );

    private static Map<String, String> lang() throws IOException {
        try (Reader reader = Files.newBufferedReader(LANG)) {
            return new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType());
        }
    }

    private static JsonObject json(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static List<TreeDefinition.Option> offeredOptions() {
        List<TreeDefinition.Option> offered = new ArrayList<>();
        ShippedGrowthData.definitions().defaultTree().orElseThrow().tracks().forEach(track -> track.tiers().forEach(tier ->
                tier.slots().forEach(slot -> slot.options().stream().filter(option -> option.offer().isPresent()).forEach(offered::add))));
        return offered;
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    @Test
    void onlyTheTwoLifeBondOptionsCarryAnOfferAndTheyShareOneSecretTier() {
        List<String> perks = offeredOptions().stream().map(TreeDefinition.Option::perkId).toList();
        assertEquals(List.of("dropzone:spouse", "dropzone:sworn_friend"), perks);
        TreeDefinition tree = ShippedGrowthData.definitions().defaultTree().orElseThrow();
        TreeDefinition.Track heart = tree.track("heart").orElseThrow();
        TreeDefinition.Tier secret = heart.tiers().get(heart.tiers().size() - 1);
        assertTrue(secret.secret());
        assertEquals(1, secret.slots().size());
        assertEquals(perks, secret.slots().get(0).options().stream().map(TreeDefinition.Option::perkId).toList());
        assertEquals(heart.tiers().size() - 1, heart.tiers().stream().filter(tier -> !tier.secret()).count());
    }

    @Test
    void everyOfferNamesATagFileWhoseItemHasAModelATextureARecipeAndLangText() throws IOException {
        Map<String, String> lang = lang();
        for (TreeDefinition.Option option : offeredOptions()) {
            TreeDefinition.Offer offer = option.offer().orElseThrow();
            Path tagFile = RESOURCES.resolve("data/dropzone/tags/item/" + path(offer.itemTag()) + ".json");
            assertTrue(Files.exists(tagFile), "tag file for " + offer.itemTag());
            JsonArray values = json(tagFile).getAsJsonArray("values");
            assertEquals(1, values.size(), offer.itemTag() + " lists one item");
            String itemId = values.get(0).getAsString();
            String itemPath = path(itemId);

            assertTrue(itemId.startsWith("dropzone:"), "the shipped tag holds a Dropzone item");
            JsonObject perkFile = json(RESOURCES.resolve("data/dropzone/dropzone/growth/perk/" + path(option.perkId()) + ".json"));
            assertEquals(itemId, perkFile.get("icon").getAsString(), "the card shows the keepsake, not an ingredient its riddle hints at");
            assertTrue(Files.exists(RESOURCES.resolve("assets/dropzone/models/item/" + itemPath + ".json")), "model for " + itemId);
            assertTrue(Files.exists(RESOURCES.resolve("assets/dropzone/textures/item/" + itemPath + ".png")), "texture for " + itemId);
            assertTrue(lang.containsKey("item.dropzone." + itemPath), "name for " + itemId);
            assertTrue(lang.containsKey("item.dropzone." + itemPath + ".hint"), "hint for " + itemId);
            assertTrue(lang.containsKey(offer.riddleKey()), "riddle " + offer.riddleKey());
            assertFalse(lang.get(offer.riddleKey()).isBlank());

            JsonObject recipe = json(RESOURCES.resolve("data/dropzone/recipe/" + itemPath + ".json"));
            assertEquals(itemId, recipe.getAsJsonObject("result").get("id").getAsString(), "recipe result for " + itemId);
            assertEquals("minecraft:crafting_shapeless", recipe.get("type").getAsString());
            assertEquals(3, recipe.getAsJsonArray("ingredients").size());
        }
    }

    @Test
    void theRecipesMatchTheDesignedIngredients() throws IOException {
        List<String> ring = ingredients("promise_ring");
        assertEquals(List.of("minecraft:diamond", "minecraft:gold_ingot", "minecraft:heart_of_the_sea"), ring);
        List<String> charm = ingredients("oath_charm");
        assertEquals(List.of("minecraft:amethyst_shard", "minecraft:echo_shard", "minecraft:gold_ingot"), charm);
    }

    private static List<String> ingredients(String recipeName) throws IOException {
        List<String> names = new ArrayList<>();
        json(RESOURCES.resolve("data/dropzone/recipe/" + recipeName + ".json")).getAsJsonArray("ingredients")
                .forEach(element -> names.add(element.getAsJsonObject().get("item").getAsString()));
        return names.stream().sorted().toList();
    }

    @Test
    void theOfferTextsExistWithTheirPlaceholders() throws IOException {
        Map<String, String> lang = lang();
        for (String key : List.of(
                "dropzone.growth.vow_sworn", "dropzone.growth.offer_missing", "item.dropzone.keepsake.use",
                "dropzone.screen.growth.keepsake", "dropzone.screen.growth.life_bond", "dropzone.screen.growth.offer",
                "dropzone.screen.growth.offer_confirm", "dropzone.screen.growth.offer_missing")) {
            assertTrue(lang.containsKey(key), key);
            assertFalse(lang.get(key).isBlank(), key);
        }
        assertTrue(lang.get("dropzone.growth.vow_sworn").contains("%1$s") && lang.get("dropzone.growth.vow_sworn").contains("%2$s"));
        assertTrue(lang.get("dropzone.screen.growth.reset_hint").toLowerCase().contains("keepsake"), "the reset hint warns that a keepsake drops");
    }

    @Test
    void everyPersonalityHasTheVowPoolsInItsAnyTierAndTheLinesFormat() throws IOException {
        List<Path> files;
        try (Stream<Path> paths = Files.list(PERSONALITIES)) {
            files = paths.filter(path -> path.toString().endsWith(".json")).toList();
        }
        assertEquals(10, files.size(), "the ten shipped personalities");
        for (Path file : files) {
            JsonObject pools = json(file).getAsJsonObject("dialogue_pools");
            for (String pool : VOW_POOLS) {
                assertTrue(pools.has(pool), file.getFileName() + " lacks " + pool);
                JsonArray lines = pools.getAsJsonObject(pool).getAsJsonArray("any");
                assertTrue(lines.size() >= 2, file.getFileName() + " " + pool + " needs at least two lines");
                for (int index = 0; index < lines.size(); index++) {
                    String line = lines.get(index).getAsString();
                    assertFalse(line.isBlank());
                    if (pool.startsWith("event.")) {
                        assertFalse(line.contains("%"), file.getFileName() + " " + pool + " is spoken raw and must hold no placeholder: " + line);
                    } else {
                        assertTrue(line.contains("%1$s") && line.contains("%2$s") && line.contains("%3$s"),
                                file.getFileName() + " " + pool + " must name the vower, the hearer and the owner: " + line);
                        String formatted = line.formatted("Subject", "Partner", "Owner", "");
                        assertFalse(formatted.contains("%") || formatted.contains("$s"), line);
                    }
                }
            }
        }
    }
}
