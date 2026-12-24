package com.dorosz.dropzone.growth.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.effect.GrowthEffect;
import com.dorosz.dropzone.social.RelationshipTier;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

public final class GrowthJson {
    public static final String EFFECT_NAMESPACE = "dropzone:";
    public static final Set<String> EFFECT_TYPES = Set.of(
            "attribute", "damage_dealt", "damage_taken", "heal_on_hit", "survive_lethal", "streak", "kill_stacks",
            "owner_hurt_window", "regen", "arrow", "bow_interval", "target_mark", "aura_damage_taken",
            "dialogue_weight", "mastery"
    );
    public static final Set<String> CONDITION_KEYS = Set.of(
            "self_health_below", "target_max_health_at_least", "first_hit_on_target", "near_owner", "out_of_combat"
    );
    public static final String DEFAULT_ICON = "minecraft:paper";

    static final Pattern RESOURCE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final int MAX_STRING_LENGTH = 256;

    private GrowthJson() {}

    public static GrowthRules parseRules(JsonElement json, List<String> problems) {
        if (!(json instanceof JsonObject object)) {
            problems.add("rules: the file is not a JSON object");
            return GrowthRules.DISABLED;
        }
        Optional<Integer> format = integer(object, "format");
        if (format.isEmpty()) {
            problems.add("rules: a whole-number \"format\" is required");
            return GrowthRules.DISABLED;
        }
        if (format.get() > GrowthRules.SUPPORTED_FORMAT) {
            problems.add("rules: format " + format.get() + " is newer than this mod supports (" + GrowthRules.SUPPORTED_FORMAT + "), growth is disabled");
            return GrowthRules.DISABLED;
        }
        GrowthRules defaults = GrowthRules.DEFAULT;
        GrowthRules rules = new GrowthRules(
                bool(object, "enabled").orElse(defaults.enabled()),
                integer(object, "max_level").orElse(defaults.maxLevel()),
                number(object, "orb_share").orElse(defaults.orbShare()),
                integer(object, "orb_share_radius").orElse(defaults.orbShareRadius()),
                number(object, "max_damage_reduction").orElse(defaults.maxDamageReduction()),
                number(object, "max_damage_bonus").orElse(defaults.maxDamageBonus())
        );
        if (!rules.isWithinLimits()) {
            problems.add("rules: a value is out of range, growth is disabled");
            return GrowthRules.DISABLED;
        }
        return rules;
    }

    public static Optional<PerkDefinition> parsePerk(String id, JsonElement json, List<String> problems) {
        String where = "perk " + id;
        if (!(json instanceof JsonObject object)) {
            problems.add(where + ": the file is not a JSON object");
            return Optional.empty();
        }
        Optional<Integer> format = integer(object, "format");
        if (format.isEmpty() || format.get() > GrowthRules.SUPPORTED_FORMAT) {
            problems.add(where + ": a \"format\" of " + GrowthRules.SUPPORTED_FORMAT + " or lower is required");
            return Optional.empty();
        }
        String icon = string(object, "icon").orElse(DEFAULT_ICON);
        if (!RESOURCE_ID.matcher(icon).matches()) {
            problems.add(where + ": icon \"" + clip(icon) + "\" is not a resource id");
            return Optional.empty();
        }
        JsonElement effectsElement = object.get("effects");
        if (!(effectsElement instanceof JsonArray effects)) {
            problems.add(where + ": \"effects\" must be an array");
            return Optional.empty();
        }
        int before = problems.size();
        List<GrowthEffect> parsedEffects = EffectJson.parseAll(effects, where, false, problems);
        if (problems.size() > before) {
            return Optional.empty();
        }
        return Optional.of(new PerkDefinition(id, icon, string(object, "requires_mod"), parsedEffects));
    }

    public static Optional<TreeDefinition> parseTree(String id, JsonElement json, List<String> problems) {
        String where = "tree " + id;
        if (!(json instanceof JsonObject object)) {
            problems.add(where + ": the file is not a JSON object");
            return Optional.empty();
        }
        Optional<Integer> format = integer(object, "format");
        if (format.isEmpty() || format.get() > GrowthRules.SUPPORTED_FORMAT) {
            problems.add(where + ": a \"format\" of " + GrowthRules.SUPPORTED_FORMAT + " or lower is required");
            return Optional.empty();
        }
        if (!(object.get("tracks") instanceof JsonArray tracksJson)) {
            problems.add(where + ": \"tracks\" must be an array");
            return Optional.empty();
        }
        int before = problems.size();
        List<TreeDefinition.Track> tracks = new ArrayList<>();
        for (int index = 0; index < tracksJson.size(); index++) {
            parseTrack(tracksJson.get(index), where + ": track " + index, problems).ifPresent(tracks::add);
        }
        if (problems.size() > before) {
            return Optional.empty();
        }
        TreeDefinition tree = new TreeDefinition(id, tracks);
        for (String problem : TreeValidator.validate(tree)) {
            problems.add(where + ": " + problem);
        }
        return problems.size() > before ? Optional.empty() : Optional.of(tree);
    }

    private static Optional<TreeDefinition.Track> parseTrack(JsonElement element, String where, List<String> problems) {
        if (!(element instanceof JsonObject track)) {
            problems.add(where + " is not an object");
            return Optional.empty();
        }
        String trackId = string(track, "id").orElse("");
        Optional<GrowthMeter> meter = string(track, "meter").flatMap(GrowthMeter::fromJsonName);
        if (meter.isEmpty()) {
            problems.add(where + " has an unknown or missing meter");
            return Optional.empty();
        }
        if (!(track.get("tiers") instanceof JsonArray tiersJson)) {
            problems.add(where + " needs a \"tiers\" array");
            return Optional.empty();
        }
        int before = problems.size();
        List<TreeDefinition.Tier> tiers = new ArrayList<>();
        for (int index = 0; index < tiersJson.size(); index++) {
            parseTier(tiersJson.get(index), where + " tier " + index, problems).ifPresent(tiers::add);
        }
        return problems.size() > before ? Optional.empty() : Optional.of(new TreeDefinition.Track(trackId, meter.get(), tiers));
    }

    private static Optional<TreeDefinition.Tier> parseTier(JsonElement element, String where, List<String> problems) {
        if (!(element instanceof JsonObject tier)) {
            problems.add(where + " is not an object");
            return Optional.empty();
        }
        Optional<TreeDefinition.Unlock> unlock = parseUnlock(tier.get("unlock"));
        if (unlock.isEmpty()) {
            problems.add(where + " has a missing or unreadable unlock");
            return Optional.empty();
        }
        if (!(tier.get("slots") instanceof JsonArray slotsJson)) {
            problems.add(where + " needs a \"slots\" array");
            return Optional.empty();
        }
        int before = problems.size();
        List<TreeDefinition.Slot> slots = new ArrayList<>();
        for (int index = 0; index < slotsJson.size(); index++) {
            parseSlot(slotsJson.get(index), where + " slot " + index, problems).ifPresent(slots::add);
        }
        if (problems.size() > before) {
            return Optional.empty();
        }
        return Optional.of(new TreeDefinition.Tier(unlock.get(), bool(tier, "secret").orElse(false), slots));
    }

    private static Optional<TreeDefinition.Unlock> parseUnlock(JsonElement element) {
        if (!(element instanceof JsonPrimitive primitive)) {
            return Optional.empty();
        }
        if (primitive.isNumber()) {
            double value = primitive.getAsDouble();
            if (!Double.isFinite(value) || value != Math.rint(value) || value < 0 || value > Integer.MAX_VALUE) {
                return Optional.empty();
            }
            return Optional.of(TreeDefinition.Unlock.atLevel((int) value));
        }
        if (primitive.isString()) {
            String name = primitive.getAsString().toUpperCase(Locale.ROOT);
            for (RelationshipTier tier : RelationshipTier.values()) {
                if (tier.name().equals(name)) {
                    return Optional.of(TreeDefinition.Unlock.atTier(tier));
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<TreeDefinition.Slot> parseSlot(JsonElement element, String where, List<String> problems) {
        if (!(element instanceof JsonObject slot)) {
            problems.add(where + " is not an object");
            return Optional.empty();
        }
        Optional<GrowthLane> lane = string(slot, "lane").flatMap(GrowthLane::fromJsonName);
        if (lane.isEmpty()) {
            problems.add(where + " has an unknown or missing lane");
            return Optional.empty();
        }
        if (!(slot.get("options") instanceof JsonArray optionsJson)) {
            problems.add(where + " needs an \"options\" array");
            return Optional.empty();
        }
        int before = problems.size();
        List<TreeDefinition.Option> options = new ArrayList<>();
        for (int index = 0; index < optionsJson.size(); index++) {
            parseOption(optionsJson.get(index), where + " option " + index, problems).ifPresent(options::add);
        }
        if (problems.size() > before) {
            return Optional.empty();
        }
        return Optional.of(new TreeDefinition.Slot(lane.get(), string(slot, "group"), options));
    }

    private static Optional<TreeDefinition.Option> parseOption(JsonElement element, String where, List<String> problems) {
        if (!(element instanceof JsonObject option)) {
            problems.add(where + " is not an object");
            return Optional.empty();
        }
        Optional<String> perk = string(option, "perk");
        if (perk.isEmpty() || !RESOURCE_ID.matcher(perk.get()).matches()) {
            problems.add(where + " needs a perk resource id");
            return Optional.empty();
        }
        Optional<TreeDefinition.Offer> offer = Optional.empty();
        JsonElement offerElement = option.get("offer");
        if (offerElement != null) {
            if (offerElement instanceof JsonObject offerObject
                    && string(offerObject, "item_tag").isPresent() && string(offerObject, "riddle").isPresent()) {
                offer = Optional.of(new TreeDefinition.Offer(string(offerObject, "item_tag").get(), string(offerObject, "riddle").get()));
            } else {
                problems.add(where + " has an offer without an item_tag and a riddle");
                return Optional.empty();
            }
        }
        return Optional.of(new TreeDefinition.Option(perk.get(), offer));
    }

    static boolean allNumbersFinite(JsonElement element) {
        if (element instanceof JsonPrimitive primitive) {
            return !primitive.isNumber() || Double.isFinite(primitive.getAsDouble());
        }
        if (element instanceof JsonObject object) {
            for (String key : object.keySet()) {
                if (!allNumbersFinite(object.get(key))) {
                    return false;
                }
            }
        } else if (element instanceof JsonArray array) {
            for (JsonElement child : array) {
                if (!allNumbersFinite(child)) {
                    return false;
                }
            }
        }
        return true;
    }

    static Optional<String> string(JsonObject object, String key) {
        return object.get(key) instanceof JsonPrimitive primitive && primitive.isString()
                ? Optional.of(primitive.getAsString()).filter(value -> value.length() <= MAX_STRING_LENGTH)
                : Optional.empty();
    }

    static Optional<Boolean> bool(JsonObject object, String key) {
        return object.get(key) instanceof JsonPrimitive primitive && primitive.isBoolean()
                ? Optional.of(primitive.getAsBoolean())
                : Optional.empty();
    }

    static Optional<Double> number(JsonObject object, String key) {
        if (object.get(key) instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double value = primitive.getAsDouble();
            return Double.isFinite(value) ? Optional.of(value) : Optional.empty();
        }
        return Optional.empty();
    }

    static Optional<Integer> integer(JsonObject object, String key) {
        return number(object, key)
                .filter(value -> value == Math.rint(value) && Math.abs(value) <= Integer.MAX_VALUE)
                .map(Double::intValue);
    }

    static String clip(String text) {
        return text.length() <= 48 ? text : text.substring(0, 48) + "...";
    }
}
