package com.dorosz.dropzone.growth.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.growth.effect.AttributeOperation;
import com.dorosz.dropzone.growth.effect.EffectConditions;
import com.dorosz.dropzone.growth.effect.GrowthEffect;
import com.dorosz.dropzone.growth.effect.LevelScale;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

final class EffectJson {
    private static final Set<String> NESTABLE_TYPES = Set.of(
            GrowthEffect.ATTRIBUTE, GrowthEffect.DAMAGE_DEALT, GrowthEffect.DAMAGE_TAKEN
    );
    private static final Set<String> TARGET_CONDITIONS = Set.of(
            "self_health_below", "target_max_health_at_least", "first_hit_on_target", "near_owner"
    );
    private static final Set<String> SELF_CONDITIONS = Set.of("self_health_below", "near_owner", "out_of_combat");
    private static final Set<String> OWNER_ONLY_CONDITIONS = Set.of("near_owner");
    private static final int MAX_WHOLE_NUMBER = 1_000_000;
    private static final int MAX_LEVEL = 1000;
    private static final double MAX_RADIUS = 128.0D;
    private static final double MAX_WEIGHT = 10.0D;
    private static final int MAX_WEIGHT_ENTRIES = 16;
    private static final int MAX_PIERCE_LEVEL = 10;
    private static final double MAX_SPEED_MULTIPLIER = 4.0D;
    private static final int MAX_BOW_INTERVAL = 200;

    private EffectJson() {}

    static List<GrowthEffect> parseAll(JsonArray array, String where, boolean nested, List<String> problems) {
        List<GrowthEffect> effects = new ArrayList<>();
        for (int index = 0; index < array.size(); index++) {
            String label = nested ? where + " nested effect " + index : where + ": effect " + index;
            parse(array.get(index), label, nested, problems).ifPresent(effects::add);
        }
        return effects;
    }

    static Optional<GrowthEffect> parse(JsonElement element, String where, boolean nested, List<String> problems) {
        if (!(element instanceof JsonObject effect)) {
            problems.add(where + " is not an object");
            return Optional.empty();
        }
        Optional<String> type = GrowthJson.string(effect, "type");
        if (type.isEmpty() || !type.get().startsWith(GrowthJson.EFFECT_NAMESPACE)
                || !GrowthJson.EFFECT_TYPES.contains(type.get().substring(GrowthJson.EFFECT_NAMESPACE.length()))) {
            problems.add(where + " has an unknown type " + GrowthJson.clip(type.orElse("(missing)")));
            return Optional.empty();
        }
        String name = type.get().substring(GrowthJson.EFFECT_NAMESPACE.length());
        int before = problems.size();
        if (!GrowthJson.allNumbersFinite(effect)) {
            problems.add(where + " holds a number that is not finite");
            return Optional.empty();
        }
        if (nested && name.equals(GrowthEffect.OWNER_HURT_WINDOW)) {
            problems.add(where + " nests a window inside a window");
            return Optional.empty();
        }
        if (nested && !NESTABLE_TYPES.contains(name)) {
            problems.add(where + " is a " + name + " effect, which a window cannot hold");
            return Optional.empty();
        }
        EffectConditions when = parseConditions(effect, name, where, problems);
        Optional<GrowthEffect> parsed = switch (name) {
            case GrowthEffect.ATTRIBUTE -> parseAttribute(effect, when, where, problems);
            case GrowthEffect.DAMAGE_DEALT -> parseDamageDealt(effect, when, where, problems);
            case GrowthEffect.DAMAGE_TAKEN -> parseDamageTaken(effect, when, where, problems);
            case GrowthEffect.HEAL_ON_HIT -> parseHealOnHit(effect, where, problems);
            case GrowthEffect.SURVIVE_LETHAL -> parseSurviveLethal(effect, where, problems);
            case GrowthEffect.STREAK -> parseStreak(effect, where, problems);
            case GrowthEffect.KILL_STACKS -> parseKillStacks(effect, where, problems);
            case GrowthEffect.OWNER_HURT_WINDOW -> parseOwnerHurtWindow(effect, where, problems);
            case GrowthEffect.REGEN -> parseRegen(effect, when, where, problems);
            case GrowthEffect.ARROW -> parseArrow(effect, where, problems);
            case GrowthEffect.BOW_INTERVAL -> parseBowInterval(effect, where, problems);
            case GrowthEffect.TARGET_MARK -> parseTargetMark(effect, where, problems);
            case GrowthEffect.AURA_DAMAGE_TAKEN -> parseAura(effect, where, problems);
            case GrowthEffect.DIALOGUE_WEIGHT -> parseDialogueWeight(effect, where, problems);
            case GrowthEffect.MASTERY -> parseMastery(effect, where, problems);
            default -> Optional.empty();
        };
        return problems.size() > before ? Optional.empty() : parsed;
    }

    private static EffectConditions parseConditions(JsonObject effect, String typeName, String where, List<String> problems) {
        JsonElement whenElement = effect.get("when");
        if (whenElement == null) {
            return EffectConditions.NONE;
        }
        if (!(whenElement instanceof JsonObject conditions)) {
            problems.add(where + " has a \"when\" that is not an object");
            return EffectConditions.NONE;
        }
        Set<String> allowed = allowedConditions(typeName);
        for (String key : conditions.keySet()) {
            if (!GrowthJson.CONDITION_KEYS.contains(key)) {
                problems.add(where + " has an unknown condition " + GrowthJson.clip(key));
            } else if (!allowed.contains(key)) {
                problems.add(where + " uses the condition " + key + ", which a " + typeName + " effect does not support");
            }
        }
        double selfHealthBelow = EffectConditions.UNSET;
        if (conditions.has("self_health_below")) {
            Optional<Double> value = GrowthJson.number(conditions, "self_health_below");
            if (value.isEmpty() || value.get() <= 0.0D || value.get() > 1.0D) {
                problems.add(where + " needs a self_health_below fraction above 0 and up to 1");
            } else {
                selfHealthBelow = value.get();
            }
        }
        double targetMaxHealth = EffectConditions.UNSET;
        if (conditions.has("target_max_health_at_least")) {
            Optional<Double> value = GrowthJson.number(conditions, "target_max_health_at_least");
            if (value.isEmpty() || value.get() <= 0.0D) {
                problems.add(where + " needs a positive target_max_health_at_least");
            } else {
                targetMaxHealth = value.get();
            }
        }
        double nearOwner = EffectConditions.UNSET;
        if (conditions.has("near_owner")) {
            Optional<Double> value = GrowthJson.number(conditions, "near_owner");
            if (value.isEmpty() || value.get() <= 0.0D || value.get() > MAX_RADIUS) {
                problems.add(where + " needs a near_owner radius above 0 and at most " + (int) MAX_RADIUS);
            } else {
                nearOwner = value.get();
            }
        }
        boolean firstHit = flag(conditions, "first_hit_on_target", where, problems);
        boolean outOfCombat = flag(conditions, "out_of_combat", where, problems);
        return new EffectConditions(selfHealthBelow, targetMaxHealth, firstHit, nearOwner, outOfCombat);
    }

    private static Set<String> allowedConditions(String typeName) {
        return switch (typeName) {
            case GrowthEffect.DAMAGE_DEALT -> TARGET_CONDITIONS;
            case GrowthEffect.DAMAGE_TAKEN, GrowthEffect.REGEN -> SELF_CONDITIONS;
            case GrowthEffect.ATTRIBUTE -> OWNER_ONLY_CONDITIONS;
            default -> Set.of();
        };
    }

    private static boolean flag(JsonObject conditions, String key, String where, List<String> problems) {
        if (!conditions.has(key)) {
            return false;
        }
        Optional<Boolean> value = GrowthJson.bool(conditions, key);
        if (value.isEmpty()) {
            problems.add(where + " needs " + key + " to be true or false");
            return false;
        }
        return value.get();
    }

    private static Optional<GrowthEffect> parseAttribute(JsonObject effect, EffectConditions when, String where, List<String> problems) {
        Optional<String> attribute = GrowthJson.string(effect, "attribute");
        if (attribute.isEmpty() || !GrowthJson.RESOURCE_ID.matcher(attribute.get()).matches()) {
            problems.add(where + " needs an attribute resource id");
        } else if (attribute.get().endsWith("attack_damage")) {
            problems.add(where + " targets the attack damage attribute, which growth never modifies");
        }
        Optional<String> operationName = GrowthJson.string(effect, "operation");
        Optional<AttributeOperation> operation = operationName.flatMap(AttributeOperation::fromJsonName);
        if (operation.isEmpty()) {
            problems.add(where + " has an unknown attribute operation " + GrowthJson.clip(operationName.orElse("(missing)")));
        }
        Optional<Double> amount = GrowthJson.number(effect, "amount");
        if (amount.isEmpty()) {
            problems.add(where + " needs a numeric amount");
        }
        Optional<LevelScale> levelScale = parseLevelScale(effect, where, problems);
        if (attribute.isEmpty() || operation.isEmpty() || amount.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new GrowthEffect.Attribute(attribute.get(), operation.get(), amount.get(), when, levelScale));
    }

    private static Optional<GrowthEffect> parseDamageDealt(JsonObject effect, EffectConditions when, String where, List<String> problems) {
        double bonus = fraction(effect, "bonus", 0.0D, 10.0D, where, problems);
        Optional<GrowthEffect.PerEnemy> perEnemy = Optional.empty();
        JsonElement perEnemyElement = effect.get("per_enemy_within");
        if (perEnemyElement != null) {
            if (perEnemyElement instanceof JsonObject perEnemyObject) {
                double radius = fraction(perEnemyObject, "radius", 0.01D, MAX_RADIUS, where + " per_enemy_within", problems);
                int max = whole(perEnemyObject, "max", 1, 64, where + " per_enemy_within", problems);
                perEnemy = Optional.of(new GrowthEffect.PerEnemy(radius, max));
            } else {
                problems.add(where + " has a per_enemy_within that is not an object");
            }
        }
        Optional<LevelScale> levelScale = parseLevelScale(effect, where, problems);
        return Optional.of(new GrowthEffect.DamageDealt(bonus, when, perEnemy, levelScale));
    }

    private static Optional<GrowthEffect> parseDamageTaken(JsonObject effect, EffectConditions when, String where, List<String> problems) {
        double reduction = fraction(effect, "reduction", 0.0D, 1.0D, where, problems);
        Optional<String> damageTag = Optional.empty();
        if (effect.has("damage_tag")) {
            damageTag = GrowthJson.string(effect, "damage_tag").filter(tag -> GrowthJson.RESOURCE_ID.matcher(tag).matches());
            if (damageTag.isEmpty()) {
                problems.add(where + " needs damage_tag to be a resource id");
            }
        }
        return Optional.of(new GrowthEffect.DamageTaken(reduction, when, damageTag));
    }

    private static Optional<GrowthEffect> parseHealOnHit(JsonObject effect, String where, List<String> problems) {
        return Optional.of(new GrowthEffect.HealOnHit(fraction(effect, "fraction", 0.0D, 1.0D, where, problems)));
    }

    private static Optional<GrowthEffect> parseSurviveLethal(JsonObject effect, String where, List<String> problems) {
        double leaveHealth = fraction(effect, "leave_health", 0.5D, 1000.0D, where, problems);
        int cooldown = whole(effect, "cooldown_ticks", 0, MAX_WHOLE_NUMBER, where, problems);
        return Optional.of(new GrowthEffect.SurviveLethal(leaveHealth, cooldown));
    }

    private static Optional<GrowthEffect> parseStreak(JsonObject effect, String where, List<String> problems) {
        double bonus = fraction(effect, "bonus", 0.0D, 10.0D, where, problems);
        int hits = whole(effect, "hits", 1, 32, where, problems);
        int window = whole(effect, "window_ticks", 1, MAX_WHOLE_NUMBER, where, problems);
        int duration = whole(effect, "duration_ticks", 1, MAX_WHOLE_NUMBER, where, problems);
        return Optional.of(new GrowthEffect.Streak(bonus, hits, window, duration));
    }

    private static Optional<GrowthEffect> parseKillStacks(JsonObject effect, String where, List<String> problems) {
        double bonus = fraction(effect, "bonus", 0.0D, 10.0D, where, problems);
        int maxStacks = whole(effect, "max_stacks", 1, 64, where, problems);
        int duration = whole(effect, "duration_ticks", 1, MAX_WHOLE_NUMBER, where, problems);
        return Optional.of(new GrowthEffect.KillStacks(bonus, maxStacks, duration));
    }

    private static Optional<GrowthEffect> parseOwnerHurtWindow(JsonObject effect, String where, List<String> problems) {
        double ownerBelow = fraction(effect, "owner_below", 0.01D, 1.0D, where, problems);
        int duration = whole(effect, "duration_ticks", 1, MAX_WHOLE_NUMBER, where, problems);
        int cooldown = whole(effect, "cooldown_ticks", 0, MAX_WHOLE_NUMBER, where, problems);
        List<GrowthEffect> nested = List.of();
        if (effect.get("effects") instanceof JsonArray nestedEffects) {
            if (nestedEffects.isEmpty()) {
                problems.add(where + " needs at least one nested effect");
            }
            nested = parseAll(nestedEffects, where, true, problems);
        } else {
            problems.add(where + " needs a nested \"effects\" array");
        }
        return Optional.of(new GrowthEffect.OwnerHurtWindow(ownerBelow, duration, cooldown, nested));
    }

    private static Optional<GrowthEffect> parseRegen(JsonObject effect, EffectConditions when, String where, List<String> problems) {
        double hearts = fraction(effect, "hearts", 0.01D, 100.0D, where, problems);
        int interval = whole(effect, "interval_ticks", 1, MAX_WHOLE_NUMBER, where, problems);
        return Optional.of(new GrowthEffect.Regen(hearts, interval, when));
    }

    private static Optional<GrowthEffect> parseArrow(JsonObject effect, String where, List<String> problems) {
        double speed = 1.0D;
        if (effect.has("speed_multiplier")) {
            speed = fraction(effect, "speed_multiplier", 1.0D, MAX_SPEED_MULTIPLIER, where, problems);
        }
        int pierce = 0;
        if (effect.has("pierce_level")) {
            pierce = whole(effect, "pierce_level", 0, MAX_PIERCE_LEVEL, where, problems);
        }
        if (!effect.has("speed_multiplier") && !effect.has("pierce_level")) {
            problems.add(where + " needs a speed_multiplier or a pierce_level");
        }
        return Optional.of(new GrowthEffect.Arrow(speed, pierce));
    }

    private static Optional<GrowthEffect> parseBowInterval(JsonObject effect, String where, List<String> problems) {
        return Optional.of(new GrowthEffect.BowInterval(whole(effect, "min_attack_interval", 1, MAX_BOW_INTERVAL, where, problems)));
    }

    private static Optional<GrowthEffect> parseTargetMark(JsonObject effect, String where, List<String> problems) {
        double bonus = fraction(effect, "bonus", 0.0D, 10.0D, where, problems);
        int duration = whole(effect, "duration_ticks", 1, MAX_WHOLE_NUMBER, where, problems);
        return Optional.of(new GrowthEffect.TargetMark(bonus, duration));
    }

    private static Optional<GrowthEffect> parseAura(JsonObject effect, String where, List<String> problems) {
        double reduction = fraction(effect, "reduction", 0.0D, 1.0D, where, problems);
        double radius = fraction(effect, "radius", 0.01D, MAX_RADIUS, where, problems);
        return Optional.of(new GrowthEffect.AuraDamageTaken(reduction, radius));
    }

    private static Optional<GrowthEffect> parseDialogueWeight(JsonObject effect, String where, List<String> problems) {
        if (!(effect.get("weights") instanceof JsonObject weightsObject) || weightsObject.size() == 0
                || weightsObject.size() > MAX_WEIGHT_ENTRIES) {
            problems.add(where + " needs a \"weights\" object with between 1 and " + MAX_WEIGHT_ENTRIES + " entries");
            return Optional.empty();
        }
        Map<String, Double> weights = new LinkedHashMap<>();
        for (String key : weightsObject.keySet()) {
            Optional<Double> weight = GrowthJson.number(weightsObject, key);
            if (key.length() > 64 || weight.isEmpty() || weight.get() < 0.0D || weight.get() > MAX_WEIGHT) {
                problems.add(where + " has a weight for " + GrowthJson.clip(key) + " that is not between 0 and " + (int) MAX_WEIGHT);
            } else {
                weights.put(key, weight.get());
            }
        }
        return Optional.of(new GrowthEffect.DialogueWeight(weights));
    }

    private static Optional<GrowthEffect> parseMastery(JsonObject effect, String where, List<String> problems) {
        return Optional.of(new GrowthEffect.Mastery(fraction(effect, "factor", 1.0D, 10.0D, where, problems)));
    }

    private static Optional<LevelScale> parseLevelScale(JsonObject effect, String where, List<String> problems) {
        JsonElement element = effect.get("level_scale");
        if (element == null) {
            return Optional.empty();
        }
        if (!(element instanceof JsonObject scale)) {
            problems.add(where + " has a level_scale that is not an object");
            return Optional.empty();
        }
        int after = whole(scale, "after", 0, MAX_LEVEL, where + " level_scale", problems);
        int cap = whole(scale, "cap", 1, MAX_LEVEL, where + " level_scale", problems);
        if (cap <= after) {
            problems.add(where + " has a level_scale cap that is not above its after level");
        }
        return Optional.of(new LevelScale(after, cap));
    }

    private static double fraction(JsonObject object, String key, double min, double max, String where, List<String> problems) {
        Optional<Double> value = GrowthJson.number(object, key);
        if (value.isEmpty() || value.get() < min || value.get() > max) {
            problems.add(where + " needs \"" + key + "\" as a number from " + min + " to " + max);
            return min;
        }
        return value.get();
    }

    private static int whole(JsonObject object, String key, int min, int max, String where, List<String> problems) {
        Optional<Integer> value = GrowthJson.integer(object, key);
        if (value.isEmpty() || value.get() < min || value.get() > max) {
            problems.add(where + " needs \"" + key + "\" as a whole number from " + min + " to " + max);
            return min;
        }
        return value.get();
    }
}
