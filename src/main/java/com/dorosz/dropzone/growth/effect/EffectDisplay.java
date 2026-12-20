package com.dorosz.dropzone.growth.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public final class EffectDisplay {
    private static final int TICKS_PER_SECOND = 20;
    private static final double HP_PER_HEART = 2.0D;
    private static final String MAX_HEALTH_ATTRIBUTE = "minecraft:generic.max_health";
    private static final Set<String> FRACTION_ATTRIBUTES = Set.of(
            "minecraft:generic.knockback_resistance",
            "irons_spellbooks:cooldown_reduction",
            "irons_spellbooks:cast_time_reduction",
            "irons_spellbooks:spell_power"
    );

    private EffectDisplay() {}

    public static List<String> values(List<GrowthEffect> effects) {
        List<String> values = new ArrayList<>();
        for (GrowthEffect effect : effects) {
            values.addAll(values(effect));
        }
        return values;
    }

    public static List<String> values(GrowthEffect effect) {
        List<String> values = new ArrayList<>();
        switch (effect) {
            case GrowthEffect.Attribute attribute -> {
                values.add(attributeAmount(attribute));
                addNearOwner(values, attribute.when());
                addLevelScale(values, attribute.levelScale());
            }
            case GrowthEffect.DamageDealt dealt -> {
                values.add(percent(dealt.bonus()));
                addSelfHealth(values, dealt.when());
                if (dealt.when().targetMaxHealthAtLeast() != EffectConditions.UNSET) {
                    values.add(number(dealt.when().targetMaxHealthAtLeast()));
                }
                addNearOwner(values, dealt.when());
                dealt.perEnemyWithin().ifPresent(perEnemy -> {
                    values.add(number(perEnemy.radius()));
                    values.add(Integer.toString(perEnemy.max()));
                });
                addLevelScale(values, dealt.levelScale());
            }
            case GrowthEffect.DamageTaken taken -> {
                values.add(percent(taken.reduction()));
                addSelfHealth(values, taken.when());
                addNearOwner(values, taken.when());
            }
            case GrowthEffect.HealOnHit heal -> values.add(percent(heal.fraction()));
            case GrowthEffect.SurviveLethal survive -> {
                values.add(number(survive.leaveHealth() / HP_PER_HEART));
                values.add(seconds(survive.cooldownTicks()));
            }
            case GrowthEffect.Streak streak -> {
                values.add(percent(streak.bonus()));
                values.add(Integer.toString(streak.hits()));
                values.add(seconds(streak.windowTicks()));
                values.add(seconds(streak.durationTicks()));
            }
            case GrowthEffect.KillStacks stacks -> {
                values.add(percent(stacks.bonus()));
                values.add(Integer.toString(stacks.maxStacks()));
                values.add(seconds(stacks.durationTicks()));
            }
            case GrowthEffect.OwnerHurtWindow window -> {
                values.add(percent(window.ownerBelow()));
                values.add(seconds(window.durationTicks()));
                values.add(seconds(window.cooldownTicks()));
                values.addAll(values(window.effects()));
            }
            case GrowthEffect.Regen regen -> {
                values.add(number(regen.hearts()));
                values.add(seconds(regen.intervalTicks()));
                addNearOwner(values, regen.when());
            }
            case GrowthEffect.Arrow arrow -> {
                if (arrow.speedMultiplier() > 1.0D) {
                    values.add(percent(arrow.speedMultiplier() - 1.0D));
                }
                if (arrow.pierceLevel() > 0) {
                    values.add(Integer.toString(arrow.pierceLevel()));
                }
            }
            case GrowthEffect.BowInterval bow -> values.add(seconds(bow.minAttackInterval()));
            case GrowthEffect.TargetMark mark -> {
                values.add(percent(mark.bonus()));
                values.add(seconds(mark.durationTicks()));
            }
            case GrowthEffect.AuraDamageTaken aura -> {
                values.add(percent(aura.reduction()));
                values.add(number(aura.radius()));
            }
            case GrowthEffect.DialogueWeight weight -> {
                for (Map.Entry<String, Double> entry : new TreeMap<>(weight.weights()).entrySet()) {
                    values.add(percent(entry.getValue() - 1.0D));
                }
            }
            case GrowthEffect.Mastery mastery -> values.add(percent(mastery.factor() - 1.0D));
        }
        return values;
    }

    private static void addSelfHealth(List<String> values, EffectConditions when) {
        if (when.selfHealthBelow() != EffectConditions.UNSET) {
            values.add(percent(when.selfHealthBelow()));
        }
    }

    private static void addNearOwner(List<String> values, EffectConditions when) {
        if (when.nearOwnerRadius() != EffectConditions.UNSET) {
            values.add(number(when.nearOwnerRadius()));
        }
    }

    private static void addLevelScale(List<String> values, Optional<LevelScale> scale) {
        scale.ifPresent(levelScale -> {
            values.add(Integer.toString(levelScale.after()));
            values.add(Integer.toString(levelScale.cap()));
        });
    }

    private static String attributeAmount(GrowthEffect.Attribute attribute) {
        if (attribute.operation() != AttributeOperation.ADD_VALUE || FRACTION_ATTRIBUTES.contains(attribute.attributeId())) {
            return percent(attribute.amount());
        }
        if (attribute.attributeId().equals(MAX_HEALTH_ATTRIBUTE)) {
            return number(attribute.amount() / HP_PER_HEART);
        }
        return number(attribute.amount());
    }

    static String percent(double fraction) {
        return number(fraction * 100.0D);
    }

    static String seconds(int ticks) {
        return number((double) ticks / TICKS_PER_SECOND);
    }

    static String number(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.005D) {
            return Long.toString(Math.round(value));
        }
        String text = String.format(Locale.ROOT, "%.2f", value);
        int end = text.length();
        while (end > 0 && text.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && text.charAt(end - 1) == '.') {
            end--;
        }
        return text.substring(0, end);
    }
}
